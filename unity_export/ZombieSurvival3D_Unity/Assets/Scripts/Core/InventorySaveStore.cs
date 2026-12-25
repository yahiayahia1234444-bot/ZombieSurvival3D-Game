using System;
using System.IO;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>Android/IL2CPP-safe atomic JSON save store with .bak recovery and txId deduplication.</summary>
    public static class InventorySaveStore
    {
        private const int MaxTxHistory = 250;

        public static string SavePath(string userId) =>
            Path.Combine(Application.persistentDataPath, $"profile_{userId}.json");

        public static void SaveAtomic(PlayerSaveProfile profile)
        {
            try
            {
                string target = SavePath(profile.userId);
                string tmp = target + ".tmp";
                string bak = target + ".bak";
                string json = JsonUtility.ToJson(profile, true);
                File.WriteAllText(tmp, json);
                if (File.Exists(target))
                {
                    if (File.Exists(bak)) File.Delete(bak);
                    File.Copy(target, bak, true);
                    File.Delete(target);
                }
                File.Move(tmp, target);
            }
            catch (Exception ex)
            {
                CrashDiagnostics.RecordError("SAVE_PROFILE", ex);
            }
        }

        public static PlayerSaveProfile Load(string userId)
        {
            string target = SavePath(userId);
            string bak = target + ".bak";
            foreach (string candidate in new[] { target, bak })
            {
                if (!File.Exists(candidate)) continue;
                try
                {
                    var loaded = JsonUtility.FromJson<PlayerSaveProfile>(File.ReadAllText(candidate));
                    if (loaded != null) return loaded;
                }
                catch (Exception ex)
                {
                    CrashDiagnostics.RecordError("LOAD_PROFILE", ex);
                }
            }
            return new PlayerSaveProfile { userId = userId };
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
