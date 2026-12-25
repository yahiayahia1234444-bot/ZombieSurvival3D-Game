using System;
using System.IO;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>
    /// Captures unhandled Unity exceptions, stage, last player action, and memory usage to persistentDataPath.
    /// </summary>
    public static class CrashDiagnostics
    {
        private static string _lastAction = "INIT";
        private static int _lastStage = 0;
        private static readonly object _fileLock = new object();
        private static bool _hooked;

        public static string LogFilePath =>
            Path.Combine(Application.persistentDataPath, "crash_logs", "latest.log");

        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.BeforeSceneLoad)]
        public static void Install()
        {
            if (_hooked) return;
            _hooked = true;
            Application.logMessageReceivedThreaded += HandleUnityLog;
            RecordAction("UNITY_BOOT", 0);
        }

        public static void RecordAction(string action, int stage = -1)
        {
            _lastAction = action;
            if (stage >= 0) _lastStage = stage;
        }

        public static void RecordError(string tag, Exception ex)
        {
            Write("ERROR", tag, $"{ex.GetType().Name}: {ex.Message}\n{ex.StackTrace}");
        }

        private static void HandleUnityLog(string condition, string stackTrace, LogType type)
        {
            if (type == LogType.Exception || type == LogType.Error)
            {
                Write(type.ToString().ToUpperInvariant(), "UNITY_LOG", $"{condition}\n{stackTrace}");
            }
        }

        private static void Write(string level, string tag, string details)
        {
            try
            {
                lock (_fileLock)
                {
                    string dir = Path.GetDirectoryName(LogFilePath);
                    if (!string.IsNullOrEmpty(dir) && !Directory.Exists(dir)) Directory.CreateDirectory(dir);
                    long mb = GC.GetTotalMemory(false) / (1024 * 1024);
                    string line = $"[{DateTime.UtcNow:O}] {level} {tag} | stage={_lastStage} | action={_lastAction} | GC={mb}MB\n  {details}\n";
                    File.AppendAllText(LogFilePath, line);
                }
            }
            catch { }
        }
    }
}
