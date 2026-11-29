using System;
using System.Collections.Generic;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PipiLauncher
{
    class Session
    {
        public string Name, Uuid, AccessToken, Xuid;
        public DateTime ExpiresUtc;
        public bool IsFresh => DateTime.UtcNow.AddMinutes(10) < ExpiresUtc;
    }

    class DeviceCodeInfo
    {
        public string DeviceCode, UserCode, VerificationUri, Message;
        public int ExpiresIn, Interval;
    }

    class AuthException : Exception
    {
        public AuthException(string msg) : base(msg) { }
    }

    /// <summary>
    /// 공식 Microsoft 로그인 (OAuth 2.0 디바이스 코드 흐름) → Xbox Live → XSTS → Minecraft 서비스.
    /// 비밀번호는 런처가 절대 보거나 다루지 않는다 (사용자는 Microsoft 공식 페이지에서 직접 로그인).
    /// </summary>
    static class Auth
    {
        const string Scope = "XboxLive.signin offline_access";
        const string MsBase = "https://login.microsoftonline.com/consumers/oauth2/v2.0/";

        static void RequireClientId(string clientId)
        {
            if (string.IsNullOrWhiteSpace(clientId))
                throw new AuthException("Microsoft 로그인용 앱 ID(msClientId)가 설정되지 않았습니다.\n서버 운영자에게 문의해 주세요. (README의 'Azure 앱 등록' 참고)");
        }

        public static async Task<DeviceCodeInfo> StartDeviceCodeAsync(string clientId, CancellationToken ct)
        {
            RequireClientId(clientId);
            var (st, body) = await Net.PostFormAsync(MsBase + "devicecode",
                new Dictionary<string, string> { ["client_id"] = clientId, ["scope"] = Scope }, ct).ConfigureAwait(false);
            var d = Json.ParseObj(body);
            if (st != 200)
                throw new AuthException("Microsoft 로그인 시작 실패: " + (d.Str("error_description") ?? d.Str("error") ?? ("HTTP " + st)));
            return new DeviceCodeInfo
            {
                DeviceCode = d.Str("device_code"),
                UserCode = d.Str("user_code"),
                VerificationUri = d.Str("verification_uri") ?? "https://www.microsoft.com/link",
                Message = d.Str("message"),
                ExpiresIn = (int)d.Long("expires_in", 900),
                Interval = (int)d.Long("interval", 5),
            };
        }

        /// <summary>사용자가 브라우저에서 코드를 입력할 때까지 폴링한 뒤 마인크래프트 세션을 만든다.</summary>
        public static async Task<Session> CompleteDeviceCodeAsync(string clientId, DeviceCodeInfo info, CancellationToken ct)
        {
            int interval = Math.Max(1, info.Interval);
            var deadline = DateTime.UtcNow.AddSeconds(info.ExpiresIn);
            while (true)
            {
                ct.ThrowIfCancellationRequested();
                if (DateTime.UtcNow > deadline) throw new AuthException("로그인 코드가 만료되었습니다. 다시 시도해 주세요.");
                await Task.Delay(interval * 1000, ct).ConfigureAwait(false);

                var (st, body) = await Net.PostFormAsync(MsBase + "token", new Dictionary<string, string>
                {
                    ["grant_type"] = "urn:ietf:params:oauth:grant-type:device_code",
                    ["client_id"] = clientId,
                    ["device_code"] = info.DeviceCode,
                }, ct).ConfigureAwait(false);
                var d = Json.ParseObj(body);
                if (st == 200) return await FromMsTokenAsync(d, ct).ConfigureAwait(false);

                switch (d.Str("error"))
                {
                    case "authorization_pending": continue;
                    case "slow_down": interval += 5; continue;
                    case "expired_token": throw new AuthException("로그인 코드가 만료되었습니다. 다시 시도해 주세요.");
                    case "authorization_declined": throw new AuthException("로그인이 취소되었습니다.");
                    default: throw new AuthException("Microsoft 로그인 실패: " + (d.Str("error_description") ?? d.Str("error") ?? ("HTTP " + st)));
                }
            }
        }

        /// <summary>저장된 토큰으로 조용히 로그인. 실패하면 null.</summary>
        public static async Task<Session> TryRestoreAsync(string clientId, CancellationToken ct)
        {
            var saved = TokenStore.Load();
            if (saved == null) return null;
            var cached = new Session
            {
                Name = saved.Str("name"), Uuid = saved.Str("uuid"), Xuid = saved.Str("xuid", "0"),
                AccessToken = saved.Str("mcToken"),
                ExpiresUtc = new DateTime(saved.Long("mcExpires", 0), DateTimeKind.Utc),
            };
            if (!string.IsNullOrEmpty(cached.AccessToken) && cached.IsFresh) return cached;

            string refresh = saved.Str("refreshToken");
            if (string.IsNullOrEmpty(refresh) || string.IsNullOrWhiteSpace(clientId)) return null;
            try
            {
                var (st, body) = await Net.PostFormAsync(MsBase + "token", new Dictionary<string, string>
                {
                    ["grant_type"] = "refresh_token",
                    ["client_id"] = clientId,
                    ["refresh_token"] = refresh,
                    ["scope"] = Scope,
                }, ct).ConfigureAwait(false);
                if (st != 200) { Log.Warn("토큰 갱신 실패 HTTP " + st); return null; }
                return await FromMsTokenAsync(Json.ParseObj(body), ct, refresh).ConfigureAwait(false);
            }
            catch (AuthException) { throw; }
            catch (Exception e) { Log.Warn("자동 로그인 실패: " + e.Message); return null; }
        }

        static async Task<Session> FromMsTokenAsync(Dictionary<string, object> ms, CancellationToken ct, string oldRefresh = null)
        {
            string msAccess = ms.Str("access_token");
            string refresh = ms.Str("refresh_token") ?? oldRefresh;

            // 1) Xbox Live
            var (st1, b1) = await Net.PostJsonAsync("https://user.auth.xboxlive.com/user/authenticate", new Dictionary<string, object>
            {
                ["Properties"] = new Dictionary<string, object> { ["AuthMethod"] = "RPS", ["SiteName"] = "user.auth.xboxlive.com", ["RpsTicket"] = "d=" + msAccess },
                ["RelyingParty"] = "http://auth.xboxlive.com",
                ["TokenType"] = "JWT",
            }, ct).ConfigureAwait(false);
            if (st1 != 200) throw new AuthException("Xbox Live 인증 실패 (HTTP " + st1 + ")");
            var xbl = Json.ParseObj(b1);
            string xblToken = xbl.Str("Token");

            // 2) XSTS
            var (st2, b2) = await Net.PostJsonAsync("https://xsts.auth.xboxlive.com/xsts/authorize", new Dictionary<string, object>
            {
                ["Properties"] = new Dictionary<string, object> { ["SandboxId"] = "RETAIL", ["UserTokens"] = new[] { xblToken } },
                ["RelyingParty"] = "rp://api.minecraftservices.com/",
                ["TokenType"] = "JWT",
            }, ct).ConfigureAwait(false);
            if (st2 != 200)
            {
                long xerr = 0;
                try { xerr = Json.ParseObj(b2).Long("XErr"); } catch { }
                throw new AuthException(XErrMessage(xerr, st2));
            }
            var xsts = Json.ParseObj(b2);
            string xstsToken = xsts.Str("Token");
            var xui = xsts.Obj("DisplayClaims").Arr("xui");
            var claim = xui.Count > 0 ? xui[0] as Dictionary<string, object> : null;
            string uhs = claim.Str("uhs");
            string xuid = claim.Str("xid") ?? "0";

            // 3) Minecraft 서비스
            var (st3, b3) = await Net.PostJsonAsync("https://api.minecraftservices.com/authentication/login_with_xbox",
                new Dictionary<string, object> { ["identityToken"] = $"XBL3.0 x={uhs};{xstsToken}" }, ct).ConfigureAwait(false);
            if (st3 == 403)
                throw new AuthException("마인크래프트 로그인 서버가 이 런처의 앱 ID를 아직 허용하지 않았습니다.\n(운영자: Azure 앱 ID를 Mojang 검토 신청서로 승인받아야 합니다. README 참고)");
            if (st3 == 429) throw new AuthException("로그인 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
            if (st3 != 200) throw new AuthException("마인크래프트 로그인 실패 (HTTP " + st3 + ")");
            var mc = Json.ParseObj(b3);
            string mcToken = mc.Str("access_token");
            long expiresIn = mc.Long("expires_in", 86400);

            // 4) 프로필 (게임 보유 확인)
            var (st4, b4) = await Net.GetAuthAsync("https://api.minecraftservices.com/minecraft/profile", mcToken, ct).ConfigureAwait(false);
            if (st4 == 404) throw new AuthException("이 계정은 마인크래프트 Java 에디션을 보유하고 있지 않습니다.\n(Xbox Game Pass 사용자는 공식 런처를 한 번 실행해 프로필을 만들어 주세요.)");
            if (st4 != 200) throw new AuthException("마인크래프트 프로필 조회 실패 (HTTP " + st4 + ")");
            var prof = Json.ParseObj(b4);

            var s = new Session
            {
                Name = prof.Str("name"),
                Uuid = prof.Str("id"),
                AccessToken = mcToken,
                Xuid = xuid,
                ExpiresUtc = DateTime.UtcNow.AddSeconds(expiresIn),
            };
            TokenStore.Save(new Dictionary<string, object>
            {
                ["refreshToken"] = refresh ?? "",
                ["mcToken"] = s.AccessToken,
                ["mcExpires"] = s.ExpiresUtc.Ticks,
                ["name"] = s.Name,
                ["uuid"] = s.Uuid,
                ["xuid"] = s.Xuid,
            });
            Log.Info("로그인 성공: " + s.Name);
            return s;
        }

        static string XErrMessage(long xerr, int status)
        {
            switch (xerr)
            {
                case 2148916233: return "이 Microsoft 계정에 Xbox 프로필이 없습니다.\nxbox.com 에 한 번 로그인해 프로필을 만든 뒤 다시 시도해 주세요.";
                case 2148916235: return "Xbox Live 를 사용할 수 없는 국가/지역의 계정입니다.";
                case 2148916236:
                case 2148916237: return "이 계정은 성인 인증이 필요합니다. xbox.com 에서 인증을 완료해 주세요.";
                case 2148916238: return "미성년자 계정입니다. 보호자가 Microsoft 가족 그룹에 추가해야 로그인할 수 있습니다.";
                default: return "Xbox 보안 토큰(XSTS) 발급 실패 (HTTP " + status + (xerr != 0 ? ", XErr " + xerr : "") + ")";
            }
        }
    }

    /// <summary>토큰 캐시. Windows DPAPI(현재 사용자 범위)로 암호화하여 auth.dat 에 저장.</summary>
    static class TokenStore
    {
        static readonly byte[] Entropy = Encoding.UTF8.GetBytes("PipiLauncher.auth.v1");

        public static void Save(Dictionary<string, object> data)
        {
            Directory.CreateDirectory(Paths.Root);
            byte[] plain = Encoding.UTF8.GetBytes(Json.Serialize(data));
            File.WriteAllBytes(Paths.AuthFile, ProtectedData.Protect(plain, Entropy, DataProtectionScope.CurrentUser));
        }

        public static Dictionary<string, object> Load()
        {
            try
            {
                if (!File.Exists(Paths.AuthFile)) return null;
                byte[] plain = ProtectedData.Unprotect(File.ReadAllBytes(Paths.AuthFile), Entropy, DataProtectionScope.CurrentUser);
                return Json.ParseObj(Encoding.UTF8.GetString(plain));
            }
            catch (Exception e) { Log.Warn("저장된 로그인 정보를 읽지 못했습니다: " + e.Message); return null; }
        }

        public static void Clear()
        {
            try { if (File.Exists(Paths.AuthFile)) File.Delete(Paths.AuthFile); } catch { }
        }
    }
}
