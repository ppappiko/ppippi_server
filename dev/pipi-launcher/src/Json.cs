using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.Web.Script.Serialization;

namespace PipiLauncher
{
    /// <summary>JavaScriptSerializer 기반 JSON 헬퍼. 객체 = Dictionary&lt;string,object&gt;, 배열 = object[]</summary>
    static class Json
    {
        static JavaScriptSerializer S() => new JavaScriptSerializer { MaxJsonLength = int.MaxValue, RecursionLimit = 1000 };

        public static object Parse(string s) => S().DeserializeObject(s);
        public static Dictionary<string, object> ParseObj(string s) => Parse(s) as Dictionary<string, object> ?? throw new FormatException("JSON 객체가 아닙니다");
        public static string Serialize(object o) => S().Serialize(o);

        public static Dictionary<string, object> Obj(this Dictionary<string, object> d, string k)
            => d != null && d.TryGetValue(k, out var v) ? v as Dictionary<string, object> : null;

        public static List<object> Arr(this Dictionary<string, object> d, string k)
        {
            var list = new List<object>();
            if (d != null && d.TryGetValue(k, out var v) && v is IList l)
                foreach (var x in l) list.Add(x);
            return list;
        }

        public static string Str(this Dictionary<string, object> d, string k, string def = null)
        {
            if (d == null || !d.TryGetValue(k, out var v) || v == null) return def;
            return v as string ?? Convert.ToString(v, CultureInfo.InvariantCulture);
        }

        public static long Long(this Dictionary<string, object> d, string k, long def = 0)
        {
            if (d == null || !d.TryGetValue(k, out var v) || v == null) return def;
            try { return Convert.ToInt64(v, CultureInfo.InvariantCulture); } catch { return def; }
        }

        public static bool Bool(this Dictionary<string, object> d, string k, bool def = false)
        {
            if (d == null || !d.TryGetValue(k, out var v) || v == null) return def;
            if (v is bool b) return b;
            return bool.TryParse(Convert.ToString(v, CultureInfo.InvariantCulture), out var r) ? r : def;
        }
    }
}
