using System;
using System.Collections.Generic;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>
    /// Balanced wave spawner using all 350 zombie variants across 13 archetypes, zero-GC ObjectPoolManager,
    /// GraphicsTier-aware horde cap, secret exploration crate placement, and anti-replay stage reward gating.
    /// </summary>
    public class StageSpawner : MonoBehaviour
    {
        public Transform playerTarget;
        public GameObject[] zombiePrefabs;
        public GameObject treasureCratePrefab;
        public CrateSystem crateSystem;
        public ObjectPoolManager poolManager;
        public GraphicsQualityManager graphicsQuality;

        public int ActiveStageNumber { get; private set; } = 1;
        public int CurrentWave { get; private set; } = 1;
        public int TotalWaves { get; private set; } = 1;
        public int AliveZombies { get; private set; }

        public event Action<ZombieAI> OnAnyZombieDefeated;
        public event Action<int> OnStageCleared;

        private List<ZombieVariantData> _allVariants;
        private StageSpec _currentSpec;
        private int _spawnedThisWave;

        private void Awake()
        {
            _allVariants = ZombieCatalog.BuildAll350();
            if (poolManager == null) poolManager = GetComponent<ObjectPoolManager>() ?? gameObject.AddComponent<ObjectPoolManager>();
        }

        public static bool CanClaimStageReward(PlayerSaveProfile profile, int stageNumber)
        {
            return profile != null && !profile.claimedStageRewardIds.Contains(stageNumber);
        }

        public void SpawnStageWave(int stageNumber)
        {
            ActiveStageNumber = stageNumber;
            _currentSpec = CampaignCatalog.GetStage(stageNumber);
            CurrentWave = 1;
            TotalWaves = Mathf.Max(1, _currentSpec.totalWaves);
            AliveZombies = 0;

            if (crateSystem != null) crateSystem.ResetForStage();

            if (treasureCratePrefab != null)
            {
                // Primary mission supply crate
                SpawnCrate(new Vector3(8f, 0f, 8f), stageNumber * 100 + 1);
                // Secret exploration bonus crate tucked behind cover
                float secAngle = (stageNumber * 1.17f) % (Mathf.PI * 2f);
                SpawnCrate(new Vector3(Mathf.Cos(secAngle) * 26f, 0f, Mathf.Sin(secAngle) * 26f), stageNumber * 100 + 2);
            }

            if (zombiePrefabs != null)
            {
                foreach (var pf in zombiePrefabs)
                {
                    if (pf != null) poolManager.Warmup(pf, 4);
                }
            }

            SpawnWaveInternal(CurrentWave);
        }

        private void SpawnCrate(Vector3 pos, int crateId)
        {
            var crateGo = Instantiate(treasureCratePrefab, pos, Quaternion.identity);
            var anim = crateGo.GetComponent<CrateLidAnimator>() ?? crateGo.AddComponent<CrateLidAnimator>();
            anim.crateId = crateId;
        }

        private void SpawnWaveInternal(int waveIndex)
        {
            if (zombiePrefabs == null || zombiePrefabs.Length == 0 || _currentSpec == null) return;

            int cap = graphicsQuality != null ? graphicsQuality.GetMaxVisibleZombies() : 14;
            int waveCount = Mathf.Clamp(Mathf.CeilToInt(_currentSpec.zombieCount / (float)TotalWaves), 3, cap);
            _spawnedThisWave = 0;

            for (int i = 0; i < waveCount; i++)
            {
                float angle = (i / (float)waveCount) * Mathf.PI * 2f + waveIndex * 0.4f;
                float radius = 19f + (i % 3) * 3.5f;
                Vector3 pos = new Vector3(Mathf.Cos(angle) * radius, 0f, Mathf.Sin(angle) * radius);

                int varIdx = (ActiveStageNumber * 7 + waveIndex * 13 + i) % _allVariants.Count;
                var variant = _allVariants[varIdx];
                if (_currentSpec.isBossStage && waveIndex == TotalWaves && i == waveCount - 1)
                {
                    variant = _allVariants[_allVariants.Count - 1];
                }

                var prefab = zombiePrefabs[i % zombiePrefabs.Length];
                var zGo = poolManager.Spawn(prefab, pos, Quaternion.identity);
                if (zGo == null) continue;

                zGo.transform.localScale = Vector3.one * variant.scale;
                var ai = zGo.GetComponent<ZombieAI>() ?? zGo.AddComponent<ZombieAI>();
                ai.poolManager = poolManager;
                ai.archetype = variant.archetype;
                ai.maxHp = 100f * _currentSpec.enemyScaleMultiplier * variant.hpMultiplier;
                ai.currentHp = ai.maxHp;
                ai.moveSpeed = 3.2f * variant.speedMultiplier;
                ai.attackDamage = 12f * variant.damageMultiplier;
                ai.targetPlayer = playerTarget;
                ai.ApplyArchetypeTuning();
                ai.OnZombieDefeated += HandleZombieDefeated;
                AliveZombies++;
                _spawnedThisWave++;
            }
        }

        private void HandleZombieDefeated(ZombieAI z)
        {
            AliveZombies = Mathf.Max(0, AliveZombies - 1);
            OnAnyZombieDefeated?.Invoke(z);

            if (AliveZombies == 0 && _spawnedThisWave > 0)
            {
                if (CurrentWave < TotalWaves)
                {
                    CurrentWave++;
                    SpawnWaveInternal(CurrentWave);
                }
                else
                {
                    OnStageCleared?.Invoke(ActiveStageNumber);
                }
            }
        }

        public void AlertNearbyZombies(Vector3 origin, float loudness)
        {
            var zombies = FindObjectsOfType<ZombieAI>();
            for (int i = 0; i < zombies.Length; i++)
            {
                zombies[i].AlertBySound(origin, loudness);
            }
        }
    }
}
