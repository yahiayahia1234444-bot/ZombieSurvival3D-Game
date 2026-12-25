using UnityEngine;
using UnityEngine.UI;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class GameHudController : MonoBehaviour
    {
        public PlayerController player;
        public ShopAndInventorySystem shop;
        public WorldEventsSystem worldEvents;
        public SurvivalStatsSystem survival;
        public StageSpawner stageSpawner;
        public QuestSystem questSystem;

        public Text hpText;
        public Text vitalsText;
        public Text ammoText;
        public Text cashText;
        public Text stageWaveText;
        public Text questText;
        public Text eventText;

        private void Update()
        {
            if (hpText != null && player != null)
                hpText.text = $"{LocalizationSystem.Get("hp")}: {Mathf.CeilToInt(player.currentHp)}/{Mathf.CeilToInt(player.maxHp)}";
            if (vitalsText != null && survival != null)
                vitalsText.text = $"{LocalizationSystem.Get("stamina")}: {Mathf.CeilToInt(survival.currentStamina)} | {LocalizationSystem.Get("hunger")}: {Mathf.CeilToInt(survival.hunger)} | {LocalizationSystem.Get("thirst")}: {Mathf.CeilToInt(survival.thirst)}";
            if (ammoText != null && player != null && player.weaponController != null)
                ammoText.text = $"{LocalizationSystem.Get("ammo")}: {player.weaponController.ammoInMag} / {player.weaponController.ammoReserve}";
            if (cashText != null && shop != null)
                cashText.text = $"${shop.Profile.cash} | Gems: {shop.Profile.gems}";
            if (stageWaveText != null && stageSpawner != null)
                stageWaveText.text = $"{LocalizationSystem.Get("stage")} {stageSpawner.ActiveStageNumber} | {LocalizationSystem.Get("wave")} {stageSpawner.CurrentWave}/{stageSpawner.TotalWaves}";
            if (questText != null && questSystem != null && questSystem.ActiveQuests.Count > 0)
            {
                var q = questSystem.ActiveQuests[0];
                string t = LocalizationSystem.IsRtl ? q.titleAr : (LocalizationSystem.CurrentLanguage == GameLanguage.French ? q.titleFr : q.titleEn);
                questText.text = $"{t} ({q.currentCount}/{q.targetCount})";
            }
            if (eventText != null && worldEvents != null)
                eventText.text = worldEvents.ActiveEventName();
        }
    }
}
