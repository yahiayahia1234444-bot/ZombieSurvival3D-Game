using System;
using System.IO;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>Atomic .tmp -> replace JSON save store preventing lost purchases across crashes.</summary>
    public static class InventorySaveStore
    {
        private const int MaxTxHistory = 200;

        public static string SavePath(string userId) =>
            Path.Combine(Application.persistentDataPath, $"profile_{userId}.json");

        public static void SaveAtomic(PlayerSaveProfile profile)
        {
            string target = SavePath(profile.userId);
            string tmp = target + ".tmp";
            string json = JsonUtility.ToJson(profile, true);
            File.WriteAllText(tmp, json);
            if (File.Exists(target)) File.Replace(tmp, target, null);
            else File.Move(tmp, target);
        }

        public static PlayerSaveProfile Load(string userId)
        {
            string target = SavePath(userId);
            if (!File.Exists(target)) return new PlayerSaveProfile { userId = userId };
            try
            {
                return JsonUtility.FromJson<PlayerSaveProfile>(File.ReadAllText(target))
                       ?? new PlayerSaveProfile { userId = userId };
            }
            catch (Exception ex)
            {
                CrashDiagnostics.RecordError("LOAD_PROFILE", ex);
                return new PlayerSaveProfile { userId = userId };
            }
        }

        public static bool TryRegisterTx(PlayerSaveProfile profile, string txId)
        {
            if (string.IsNullOrEmpty(txId)) return true;
            if (profile.processedTxIds.Contains(txId)) return false;
            profile.processedTxIds.Add(txId);
            if (profile.processedTxIds.Count > MaxTxHistory)
                profile.processedTxIds.RemoveAt(0);
            return true;
        }
    }
}
