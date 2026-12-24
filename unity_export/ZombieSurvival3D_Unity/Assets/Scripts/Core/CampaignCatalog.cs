using System;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    [Serializable]
    public class StageSpec
    {
        public int stageNumber;
        public ZoneId zone;
        public bool isBossStage;
        public int totalWaves;
        public int zombieCount;
        public float enemyScaleMultiplier;
        public float timeOfDayHours;
        public int rewardCash;
        public int rewardGems;
    }

    public static class CampaignCatalog
    {
        public const int TotalStages = 400;

        public static StageSpec GetStage(int stageNumber)
        {
            int s = Mathf.Clamp(stageNumber, 1, TotalStages);
            var zones = (ZoneId[])Enum.GetValues(typeof(ZoneId));
            ZoneId zone = zones[((s - 1) / 3) % zones.Length];
            bool isBoss = (s % 5 == 0);
            return new StageSpec
            {
                stageNumber = s,
                zone = zone,
                isBossStage = isBoss,
                totalWaves = isBoss ? 3 : Math.Min(4, 2 + s / 4),
                zombieCount = Math.Min(28, 4 + s * 2),
                enemyScaleMultiplier = 1f + (s - 1) * 0.16f,
                timeOfDayHours = ((s * 3.7f) % 24f),
                rewardCash = 40 + s * 15,
                rewardGems = isBoss ? 2 : 0
            };
        }
    }
}
