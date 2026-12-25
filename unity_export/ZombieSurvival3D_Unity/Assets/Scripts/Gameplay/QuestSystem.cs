using System;
using System.Collections.Generic;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>
    /// Generates Main & Side Quests per stage, tracks live progress, and awards rewards once (anti-replay protected).
    /// </summary>
    public class QuestSystem : MonoBehaviour
    {
        public List<QuestSpecData> ActiveQuests = new List<QuestSpecData>();
        public event Action<QuestSpecData> OnQuestCompleted;

        public void LoadForStage(int stageNumber, PlayerSaveProfile profile)
        {
            ActiveQuests.Clear();
            var spec = CampaignCatalog.GetStage(stageNumber);
            string mainId = $"MAIN_STG_{stageNumber}";
            string sideId = $"SIDE_CRATE_{stageNumber}";

            var mainQuest = new QuestSpecData
            {
                questId = mainId,
                titleEn = spec.isBossStage ? $"Defeat Stage {stageNumber} Boss" : $"Eliminate {spec.zombieCount} Infected",
                titleAr = spec.isBossStage ? $"اهزم زعيم المرحلة {stageNumber}" : $"اقضِ على {spec.zombieCount} زومبي",
                titleFr = spec.isBossStage ? $"Vaincre le boss du niveau {stageNumber}" : $"Eliminer {spec.zombieCount} infectes",
                isSideQuest = false,
                targetCount = Mathf.Max(4, spec.zombieCount),
                rewardCash = spec.rewardCash,
                rewardGems = spec.rewardGems,
                completed = profile != null && profile.completedQuestIds.Contains(mainId),
                rewardClaimed = profile != null && profile.completedQuestIds.Contains(mainId)
            };

            var sideQuest = new QuestSpecData
            {
                questId = sideId,
                titleEn = "Open Supply Crate",
                titleAr = "افتح صندوق الإمدادات",
                titleFr = "Ouvrir la caisse de ravitaillement",
                isSideQuest = true,
                targetCount = 1,
                rewardCash = 35 + stageNumber * 4,
                rewardGems = 0,
                completed = profile != null && profile.completedQuestIds.Contains(sideId),
                rewardClaimed = profile != null && profile.completedQuestIds.Contains(sideId)
            };

            ActiveQuests.Add(mainQuest);
            ActiveQuests.Add(sideQuest);
        }

        public void RecordZombieKill(PlayerSaveProfile profile) => Advance(false, 1, profile);
        public void RecordCrateOpened(PlayerSaveProfile profile) => Advance(true, 1, profile);

        private void Advance(bool sideQuest, int delta, PlayerSaveProfile profile)
        {
            for (int i = 0; i < ActiveQuests.Count; i++)
            {
                var q = ActiveQuests[i];
                if (q.isSideQuest != sideQuest || q.completed) continue;
                q.currentCount = Mathf.Min(q.targetCount, q.currentCount + delta);
                if (q.currentCount >= q.targetCount)
                {
                    q.completed = true;
                    if (!q.rewardClaimed && profile != null && !profile.completedQuestIds.Contains(q.questId))
                    {
                        q.rewardClaimed = true;
                        profile.completedQuestIds.Add(q.questId);
                        profile.cash += q.rewardCash;
                        profile.gems += q.rewardGems;
                        InventorySaveStore.SaveAtomic(profile);
                    }
                    OnQuestCompleted?.Invoke(q);
                }
            }
        }
    }
}
