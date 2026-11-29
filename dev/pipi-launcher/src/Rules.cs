using System;
using System.Collections;
using System.Collections.Generic;
using System.Text.RegularExpressions;

namespace PipiLauncher
{
    /// <summary>Mojang 버전 JSON 의 rules 배열 평가 (라이브러리/인자)</summary>
    static class Rules
    {
        public static bool Allowed(object rulesObj, IDictionary<string, bool> features = null)
        {
            if (!(rulesObj is IList rules) || rules.Count == 0) return true;
            bool allowed = false;
            foreach (var o in rules)
            {
                if (!(o is Dictionary<string, object> r)) continue;
                bool match = true;

                var os = r.Obj("os");
                if (os != null)
                {
                    string name = os.Str("name");
                    if (name != null && name != "windows") match = false;
                    string arch = os.Str("arch");
                    if (arch != null)
                    {
                        // "x86" 규칙은 32비트 JVM 전용 인자. 우리는 64비트 런타임을 사용한다.
                        bool is32 = !Environment.Is64BitOperatingSystem;
                        if (arch == "x86" && !is32) match = false;
                        if (arch != "x86" && arch != "x86_64" && arch != "amd64") match = false;
                    }
                    string ver = os.Str("version");
                    if (ver != null)
                    {
                        try { if (!Regex.IsMatch(Environment.OSVersion.Version.ToString(), ver)) match = false; } catch { }
                    }
                }

                var feats = r.Obj("features");
                if (feats != null)
                {
                    foreach (var kv in feats)
                    {
                        bool want = kv.Value is bool b && b;
                        bool have = features != null && features.TryGetValue(kv.Key, out var h) && h;
                        if (want != have) { match = false; break; }
                    }
                }

                if (match) allowed = r.Str("action") == "allow";
            }
            return allowed;
        }
    }
}
