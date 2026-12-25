using System;
using System.IO;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>Central bootstrapper connecting every Zombie Survival 3D system inside Unity.</summary>
    public class GameManager : MonoBehaviour
    {
        public int activeStage = 1;
        public PlayerController player;
        public StageSpawner stageSpawner;
        public CrateSystem crateSystem;
        public ShopAndInventorySystem shopAndInventory;
        public WorldEventsSystem worldEvents;
        public ShelterSystem shelter;
        public SurvivorSystem survivors;
        public DayNightWeatherController dayNight;
        public GameServerWebSocketClient serverClient;
        public AudioManager audioManager;
        public SurvivalStatsSystem survivalStats;
        public QuestSystem questSystem;
        public AchievementsSystem achievements;
        public GraphicsQualityManager graphicsQuality;
        public BiomeEnvironmentBuilder biomeBuilder;
        public ObjectPoolManager poolManager;
        public GameObject[] characterPrefabs;
        public GameObject[] weaponPrefabs;

        private void Start()
        {
            CrashDiagnostics.Install();

            if (shopAndInventory != null && shopAndInventory.Profile != null)
            {
                var p = shopAndInventory.Profile;
                LocalizationSystem.SetLanguage(p.languageCode);
                if (graphicsQuality != null) graphicsQuality.Apply(p.graphicsTier, p.targetFps);
                if (shelter != null) shelter.LoadFromProfile(p);
                ApplySelectedCharacter(p.selectedCharacter);
                ApplyEquippedWeapon(p.equippedWeapon);

                if (player != null && shelter != null)
                {
                    player.maxHp += shelter.GetMedBayMaxHpBonus();
                    player.currentHp = player.maxHp;
                }

                int chosenStage = PlayerPrefs.GetInt(MainMenuController.PrefSelectedStageKey, p.highestStage);
                activeStage = Mathf.Clamp(chosenStage, 1, Mathf.Max(1, Mathf.Min(CampaignCatalog.TotalStages, p.highestStage)));

                shopAndInventory.OnPurchaseConfirmed += itemId =>
                {
                    if (shopAndInventory.Profile.ownedWeapons.Contains(itemId))
                        ApplyEquippedWeapon(itemId);
                };
            }

            if (crateSystem != null)
            {
                crateSystem.OnCrateOpened += (crateId, cash, gems) =>
                {
                    if (shopAndInventory != null)
                    {
                        float bonus = shelter != null ? shelter.GetWatchtowerCashBonus() : 1f;
                        shopAndInventory.Profile.cash += Mathf.RoundToInt(cash * bonus);
                        shopAndInventory.Profile.gems += gems;
                        shopAndInventory.Profile.scrap += 2;
                        shopAndInventory.Profile.herbs += 1;
                        if (questSystem != null) questSystem.RecordCrateOpened(shopAndInventory.Profile);
                        InventorySaveStore.SaveAtomic(shopAndInventory.Profile);
                    }
                    if (audioManager != null) audioManager.PlayCrateOpen();
                };
            }

            if (stageSpawner != null)
            {
                stageSpawner.graphicsQuality = graphicsQuality;
                stageSpawner.poolManager = poolManager;
                stageSpawner.OnAnyZombieDefeated += HandleZombieDefeated;
                stageSpawner.OnStageCleared += HandleStageCleared;
            }

            LoadStage(activeStage);
        }

        public void ApplySelectedCharacter(string characterId)
        {
            var preset = CharacterCatalog.FindById(characterId);
            if (preset == null || player == null) return;
            player.moveSpeed = preset.baseSpeed;
            player.maxHp = 100f + preset.bonusHp + (shelter != null ? shelter.GetMedBayMaxHpBonus() : 0f);
            player.currentHp = player.maxHp;

            if (characterPrefabs == null || characterPrefabs.Length == 0) return;
            string modelName = Path.GetFileNameWithoutExtension(preset.modelAssetPath);
            foreach (var pf in characterPrefabs)
            {
                if (pf == null || !pf.name.Contains(modelName)) continue;
                var visual = player.transform.Find("ActiveCharacterVisual");
                if (visual != null) Destroy(visual.gameObject);
                var go = Instantiate(pf, player.transform);
                go.name = "ActiveCharacterVisual";
                go.transform.localPosition = Vector3.zero;
                go.transform.localRotation = Quaternion.identity;
                player.rigAnimator = go.GetComponent<ProceduralRigAnimator>();
                break;
            }
        }

        public void ApplyEquippedWeapon(string weaponId)
        {
            if (player == null || player.weaponController == null) return;
            var spec = WeaponCatalog.BuildAll50().Find(w => w.id == weaponId);
            if (spec == null) return;
            player.weaponController.activeWeapon = spec;
            player.weaponController.ammoInMag = spec.magSize;

            if (weaponPrefabs == null || weaponPrefabs.Length == 0) return;
            string modelName = Path.GetFileNameWithoutExtension(spec.modelAssetPath);
            foreach (var pf in weaponPrefabs)
            {
                if (pf == null || !pf.name.Contains(modelName)) continue;
                player.weaponController.EquipWeaponModel(pf);
                break;
            }
        }

        public void LoadStage(int stageNumber)
        {
            activeStage = Mathf.Clamp(stageNumber, 1, CampaignCatalog.TotalStages);
            var spec = CampaignCatalog.GetStage(activeStage);
            CrashDiagnostics.RecordAction("LOAD_STAGE", activeStage);

            if (biomeBuilder != null) biomeBuilder.BuildZone(spec.zone, activeStage * 31);
            if (dayNight != null)
            {
                dayNight.timeOfDayHours = spec.timeOfDayHours;
                dayNight.ApplyWeather(ZoneCatalog.ForZone(spec.zone).weather);
            }
            if (questSystem != null && shopAndInventory != null)
                questSystem.LoadForStage(activeStage, shopAndInventory.Profile);
            if (stageSpawner != null)
                stageSpawner.SpawnStageWave(activeStage);
        }

        private void HandleZombieDefeated(ZombieAI z)
        {
            if (shopAndInventory == null || shopAndInventory.Profile == null) return;
            var p = shopAndInventory.Profile;
            p.totalKills++;
            if (questSystem != null) questSystem.RecordZombieKill(p);
            if (achievements != null) achievements.EvaluateProgress(p);
        }

        private void HandleStageCleared(int stageNumber)
        {
            if (shopAndInventory == null || shopAndInventory.Profile == null) return;
            var p = shopAndInventory.Profile;
            if (!p.clearedStages.Contains(stageNumber)) p.clearedStages.Add(stageNumber);
            if (stageNumber + 1 > p.highestStage) p.highestStage = Mathf.Min(CampaignCatalog.TotalStages, stageNumber + 1);

            // Anti-replay: award stage cash/gems only ONCE per stage
            if (StageSpawner.CanClaimStageReward(p, stageNumber))
            {
                var spec = CampaignCatalog.GetStage(stageNumber);
                p.claimedStageRewardIds.Add(stageNumber);
                float bonus = shelter != null ? shelter.GetWatchtowerCashBonus() : 1f;
                p.cash += Mathf.RoundToInt(spec.rewardCash * bonus);
                p.gems += spec.rewardGems;
                string txId = $"STG_{stageNumber}_{Guid.NewGuid():N}";
                InventorySaveStore.TryRegisterTx(p, txId);
                if (serverClient != null && serverClient.IsConnected)
                    _ = serverClient.ReportStageClearAsync(stageNumber, txId);
            }

            if (achievements != null) achievements.EvaluateProgress(p);
            InventorySaveStore.SaveAtomic(p);
        }

        private void OnApplicationPause(bool paused)
        {
            if (paused) SaveAll();
        }

        private void OnApplicationQuit()
        {
            SaveAll();
        }

        public void SaveAll()
        {
            if (survivalStats != null) survivalStats.FlushToProfile(false);
            if (shopAndInventory != null && shopAndInventory.Profile != null)
                InventorySaveStore.SaveAtomic(shopAndInventory.Profile);
        }
    }
}
