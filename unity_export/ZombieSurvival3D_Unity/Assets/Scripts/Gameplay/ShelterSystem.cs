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

        public bool UpgradeRoom(ShelterRoom room)
        {
            switch (room)
            {
                case ShelterRoom.Armory: if (armoryLevel < 5) { armoryLevel++; return true; } break;
                case ShelterRoom.MedBay: if (medBayLevel < 5) { medBayLevel++; return true; } break;
                case ShelterRoom.Watchtower: if (watchtowerLevel < 5) { watchtowerLevel++; return true; } break;
                case ShelterRoom.Generator: if (generatorLevel < 5) { generatorLevel++; return true; } break;
            }
            return false;
        }
    }
}
