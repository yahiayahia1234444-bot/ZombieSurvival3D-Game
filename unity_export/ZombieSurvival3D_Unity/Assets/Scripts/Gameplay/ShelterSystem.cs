using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class ShelterSystem : MonoBehaviour
    {
        public int armoryLevel = 1;
        public int medBayLevel = 1;
        public int watchtowerLevel = 1;
        public int generatorLevel = 1;

        public void LoadFromProfile(PlayerSaveProfile profile)
        {
            if (profile == null) return;
            armoryLevel = Mathf.Clamp(profile.armoryLevel, 1, 5);
            medBayLevel = Mathf.Clamp(profile.medBayLevel, 1, 5);
            watchtowerLevel = Mathf.Clamp(profile.watchtowerLevel, 1, 5);
            generatorLevel = Mathf.Clamp(profile.generatorLevel, 1, 5);
        }

        public float GetArmoryDamageMultiplier() => 1f + (armoryLevel - 1) * 0.08f;
        public float GetMedBayMaxHpBonus() => (medBayLevel - 1) * 15f;
        public float GetWatchtowerCashBonus() => 1f + (watchtowerLevel - 1) * 0.1f;

        public bool UpgradeRoom(ShelterRoom room, PlayerSaveProfile profile = null)
        {
            int curLevel = room == ShelterRoom.Armory ? armoryLevel
                : room == ShelterRoom.MedBay ? medBayLevel
                : room == ShelterRoom.Watchtower ? watchtowerLevel : generatorLevel;

            if (curLevel >= 5) return false;
            int cashCost = curLevel * 120;
            int scrapCost = curLevel * 3;

            if (profile != null && (profile.cash < cashCost || profile.scrap < scrapCost)) return false;

            if (profile != null)
            {
                profile.cash -= cashCost;
                profile.scrap -= scrapCost;
            }

            switch (room)
            {
                case ShelterRoom.Armory: armoryLevel++; break;
                case ShelterRoom.MedBay: medBayLevel++; break;
                case ShelterRoom.Watchtower: watchtowerLevel++; break;
                case ShelterRoom.Generator: generatorLevel++; break;
            }

            if (profile != null)
            {
                profile.armoryLevel = armoryLevel;
                profile.medBayLevel = medBayLevel;
                profile.watchtowerLevel = watchtowerLevel;
                profile.generatorLevel = generatorLevel;
                InventorySaveStore.SaveAtomic(profile);
            }
            return true;
        }
    }
}
