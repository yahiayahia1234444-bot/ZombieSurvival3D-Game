using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    public class SurvivorSystem : MonoBehaviour
    {
        public List<string> GetUnlockedSurvivors(int highestStage)
        {
            var unlocked = new List<string>();
            if (highestStage >= 1) unlocked.Add("Tariq - Field Mechanic");
            if (highestStage >= 5) unlocked.Add("Nadia - Combat Medic");
            if (highestStage >= 15) unlocked.Add("Khaled - Recon Scout");
            if (highestStage >= 30) unlocked.Add("Salma - Ammo Specialist");
            if (highestStage >= 60) unlocked.Add("Yousef - Radio Operator");
            if (highestStage >= 100) unlocked.Add("Lina - Watchtower Sniper");
            return unlocked;
        }
    }
}
