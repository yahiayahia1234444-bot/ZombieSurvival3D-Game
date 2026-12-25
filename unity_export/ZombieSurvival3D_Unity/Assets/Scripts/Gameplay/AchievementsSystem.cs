using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class AchievementsSystem : MonoBehaviour
    {
        public void EvaluateProgress(PlayerSaveProfile profile) => CheckUnlocks(profile);

        public void CheckUnlocks(PlayerSaveProfile profile)
        {
            if (profile == null) return;
            TryUnlock(profile, "ach_first_blood", profile.totalKills >= 1, 50);
            TryUnlock(profile, "ach_hunter_100", profile.totalKills >= 100, 200);
            TryUnlock(profile, "ach_slayer_500", profile.totalKills >= 500, 500);
            TryUnlock(profile, "ach_stage_10", profile.highestStage >= 10, 250);
            TryUnlock(profile, "ach_stage_50", profile.highestStage >= 50, 600);
            TryUnlock(profile, "ach_stage_100", profile.highestStage >= 100, 1200);
            TryUnlock(profile, "ach_stage_400", profile.highestStage >= 400, 5000);
            TryUnlock(profile, "ach_armory_5", profile.ownedWeapons.Count >= 5, 300);
            TryUnlock(profile, "ach_armory_15", profile.ownedWeapons.Count >= 15, 900);
            TryUnlock(profile, "ach_shelter_master", profile.armoryLevel >= 5 && profile.medBayLevel >= 5 && profile.watchtowerLevel >= 5 && profile.generatorLevel >= 5, 1500);
        }

        private void TryUnlock(PlayerSaveProfile p, string id, bool cond, int rewardCash)
        {
            if (!cond || p.unlockedAchievements.Contains(id)) return;
            p.unlockedAchievements.Add(id);
            p.cash += rewardCash;
            InventorySaveStore.SaveAtomic(p);
        }
    }
}
