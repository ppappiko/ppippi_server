using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PipiLauncher
{
    static class Net
    {
        public static readonly HttpClient Http;

        static Net()
        {
            ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
            ServicePointManager.DefaultConnectionLimit = 32;
            Http = new HttpClient(new HttpClientHandler { AutomaticDecompression = DecompressionMethods.GZip | DecompressionMethods.Deflate })
            { Timeout = TimeSpan.FromMinutes(10) };
            Http.DefaultRequestHeaders.UserAgent.ParseAdd("PipiLauncher/1.0");
        }

        static bool IsHttp(string url) => url.StartsWith("http://", StringComparison.OrdinalIgnoreCase) || url.StartsWith("https://", StringComparison.OrdinalIgnoreCase);

        static string LocalPath(string url) => url.StartsWith("file:", StringComparison.OrdinalIgnoreCase) ? new Uri(url).LocalPath : url;

        /// <summary>http(s) 또는 로컬 파일 경로/file:// 를 문자열로 읽는다 (운영자 테스트용 로컬 manifest 지원)</summary>
        public static async Task<string> GetStringAsync(string url, CancellationToken ct, bool noCache = false)
        {
            if (!IsHttp(url)) return File.ReadAllText(LocalPath(url), Encoding.UTF8);
            using (var req = new HttpRequestMessage(HttpMethod.Get, url))
            {
                if (noCache) req.Headers.CacheControl = new CacheControlHeaderValue { NoCache = true };
                using (var r = await Http.SendAsync(req, ct).ConfigureAwait(false))
                {
                    if (!r.IsSuccessStatusCode) throw new IOException($"다운로드 실패 ({(int)r.StatusCode}): {url}");
                    var bytes = await r.Content.ReadAsByteArrayAsync().ConfigureAwait(false);
                    return Encoding.UTF8.GetString(bytes);
                }
            }
        }

        public static async Task<(int status, string body)> SendAsync(HttpMethod method, string url, HttpContent content, string bearer, CancellationToken ct)
        {
            using (var req = new HttpRequestMessage(method, url) { Content = content })
            {
                req.Headers.Accept.Add(new MediaTypeWithQualityHeaderValue("application/json"));
                if (bearer != null) req.Headers.Authorization = new AuthenticationHeaderValue("Bearer", bearer);
                using (var r = await Http.SendAsync(req, ct).ConfigureAwait(false))
                    return ((int)r.StatusCode, await r.Content.ReadAsStringAsync().ConfigureAwait(false));
            }
        }

        public static Task<(int status, string body)> PostFormAsync(string url, Dictionary<string, string> form, CancellationToken ct)
            => SendAsync(HttpMethod.Post, url, new FormUrlEncodedContent(form), null, ct);

        public static Task<(int status, string body)> PostJsonAsync(string url, object body, CancellationToken ct)
            => SendAsync(HttpMethod.Post, url, new StringContent(Json.Serialize(body), Encoding.UTF8, "application/json"), null, ct);

        public static Task<(int status, string body)> GetAuthAsync(string url, string bearer, CancellationToken ct)
            => SendAsync(HttpMethod.Get, url, null, bearer, ct);

        public static string Sha1OfFile(string path)
        {
            using (var sha = SHA1.Create())
            using (var fs = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read, 1 << 16))
                return string.Concat(sha.ComputeHash(fs).Select(b => b.ToString("x2")));
        }

        /// <summary>url → path. .part 에 받은 뒤 SHA-1 확인 후 교체. 3회 재시도.</summary>
        public static async Task DownloadFileAsync(string url, string path, string sha1, Action<long> onBytes, CancellationToken ct)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(path));
            string part = path + ".part";
            Exception last = null;
            for (int attempt = 1; attempt <= 3; attempt++)
            {
                long reported = 0;
                try
                {
                    if (!IsHttp(url))
                    {
                        File.Copy(LocalPath(url), part, true);
                        reported = new FileInfo(part).Length;
                        onBytes?.Invoke(reported);
                    }
                    else
                    {
                        using (var r = await Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false))
                        {
                            if (!r.IsSuccessStatusCode) throw new IOException($"HTTP {(int)r.StatusCode}: {url}");
                            using (var src = await r.Content.ReadAsStreamAsync().ConfigureAwait(false))
                            using (var dst = new FileStream(part, FileMode.Create, FileAccess.Write, FileShare.None, 1 << 16))
                            {
                                var buf = new byte[1 << 16];
                                int n;
                                while ((n = await src.ReadAsync(buf, 0, buf.Length, ct).ConfigureAwait(false)) > 0)
                                {
                                    await dst.WriteAsync(buf, 0, n, ct).ConfigureAwait(false);
                                    reported += n;
                                    onBytes?.Invoke(n);
                                }
                            }
                        }
                    }
                    if (!string.IsNullOrEmpty(sha1))
                    {
                        string got = Sha1OfFile(part);
                        if (!got.Equals(sha1, StringComparison.OrdinalIgnoreCase))
                            throw new IOException($"파일 검증 실패 (sha1 {got} ≠ {sha1}): {url}");
                    }
                    if (File.Exists(path)) File.Delete(path);
                    File.Move(part, path);
                    return;
                }
                catch (OperationCanceledException) { TryDelete(part); throw; }
                catch (Exception e)
                {
                    last = e;
                    TryDelete(part);
                    onBytes?.Invoke(-reported); // 진행률 되돌리기
                    Log.Warn($"다운로드 재시도 {attempt}/3: {url} - {e.Message}");
                    await Task.Delay(800 * attempt, ct).ConfigureAwait(false);
                }
            }
            throw new IOException("다운로드에 실패했습니다: " + url, last);
        }

        static void TryDelete(string p) { try { if (File.Exists(p)) File.Delete(p); } catch { } }
    }

    class DlItem
    {
        public string Url, Path, Sha1;
        public long Size;
        /// <summary>true 면 기존 파일도 sha1 로 검사 (모드처럼 작은 파일). false 면 크기만 맞으면 건너뜀.</summary>
        public bool Strict;

        public DlItem(string url, string path, string sha1, long size, bool strict = false)
        { Url = url; Path = path; Sha1 = sha1; Size = size; Strict = strict; }

        public bool IsSatisfied()
        {
            if (!File.Exists(Path)) return false;
            long len = new FileInfo(Path).Length;
            if (Size > 0 && len != Size) return false;
            if ((Strict || Size <= 0) && !string.IsNullOrEmpty(Sha1))
                return Net.Sha1OfFile(Path).Equals(Sha1, StringComparison.OrdinalIgnoreCase);
            return true;
        }
    }

    static class DownloadQueue
    {
        /// <summary>병렬 다운로드. progress(doneBytes, totalBytes, doneFiles, totalFiles)</summary>
        public static async Task RunAsync(IEnumerable<DlItem> all, Action<long, long, int, int> progress, CancellationToken ct, int parallel = 8)
        {
            var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            var todo = new List<DlItem>();
            foreach (var it in all)
            {
                if (!seen.Add(it.Path)) continue;
                ct.ThrowIfCancellationRequested();
                if (!it.IsSatisfied()) todo.Add(it);
            }
            if (todo.Count == 0) { progress?.Invoke(1, 1, 0, 0); return; }

            long total = todo.Sum(t => Math.Max(0, t.Size)), done = 0;
            int filesDone = 0, idx = -1;
            progress?.Invoke(0, total, 0, todo.Count);
            var errors = new List<Exception>();

            async Task Worker()
            {
                while (true)
                {
                    int i = Interlocked.Increment(ref idx);
                    if (i >= todo.Count || ct.IsCancellationRequested) return;
                    var t = todo[i];
                    try
                    {
                        await Net.DownloadFileAsync(t.Url, t.Path, t.Sha1, n =>
                        {
                            long d = Interlocked.Add(ref done, n);
                            progress?.Invoke(d, total, filesDone, todo.Count);
                        }, ct).ConfigureAwait(false);
                        int f = Interlocked.Increment(ref filesDone);
                        progress?.Invoke(Interlocked.Read(ref done), total, f, todo.Count);
                    }
                    catch (OperationCanceledException) { return; }
                    catch (Exception e) { lock (errors) errors.Add(e); return; }
                }
            }

            await Task.WhenAll(Enumerable.Range(0, Math.Min(parallel, todo.Count)).Select(_ => Task.Run(Worker))).ConfigureAwait(false);
            ct.ThrowIfCancellationRequested();
            if (errors.Count > 0) throw errors[0];
        }
    }
}
