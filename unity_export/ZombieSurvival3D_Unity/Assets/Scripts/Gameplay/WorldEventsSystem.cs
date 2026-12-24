using System;
using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    public class WorldEventsSystem : MonoBehaviour
    {
        private static readonly string[] EventNames =
            { "Air Supply Drop (x1.5)", "Blood Moon Surge (x2.0)", "Bunker B1 Distress (x1.6)", "Seaport Convoy (x1.4)" };

        public string ActiveEventName()
        {
            long window = DateTimeOffset.UtcNow.ToUnixTimeSeconds() / (6 * 3600);
            return EventNames[Mathf.Abs((int)(window % EventNames.Length))];
        }
    }
}
