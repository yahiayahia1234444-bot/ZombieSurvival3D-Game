using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    public enum GraphicsTier { Low = 0, Medium = 1, High = 2, Ultra = 3 }
    public enum LootKind { Ammo, Cash, Grenade, Scrap, Gunpowder, Herbs, Electronics, TreasureChest, RareParts }
    public enum ShelterRoom { Armory, MedBay, Watchtower, Generator }
    public enum GameMode { SoloOffline, SoloOnline, CoopSquad, Pvp1v1, Pvp2v2, Pvp3v3, Pvp4v4 }
    public enum WeaponCategory { Pistol, SMG, Rifle, Shotgun, Sniper, Heavy, Energy }
    public enum WeatherKind { Clear, Rain, Snow, Sandstorm, Fog, Spores, Ash }

    public enum ZombieArchetype
    {
        NORMAL, FAST, STRONG, ARMORED, MUTANT, RANGED, BIOME, HAZARD, EXPLOSIVE, GIANT, BOSS,
        HAZMAT_RUNNER, COLOSSUS_BOSS
    }

    public enum CharacterPresetId
    {
        FARES_TACTICAL, KAREEM_SWAT, OMAR_SCOUT, TARIQ_MEDIC, YOUSSEF_ENGINEER,
        RAMI_SNIPER, ZAYD_HEAVY, HASSAN_DESERT, SALMA_SURVIVOR, NADA_RECON,
        CYBER_VANGUARD, AMIRA_SCIENTIST, RIMA_WINTER, DANA_SHADOW, YASMIN_CAPTAIN,
        // 5 new bonus characters
        BILAL_PILOT, FARAH_BIOCHEM, ADEL_BREACHER, NOUR_SHARPSHOOTER, SAMI_HAZMAT
    }

    public enum ZoneId
    {
        ABANDONED_CITY, DARK_FOREST, SECRET_LAB, MILITARY_BASE, ABANDONED_HOSPITAL,
        INDUSTRIAL_ZONE, INFECTED_VILLAGE, RESTRICTED_AREA, SNOW_MOUNTAINS, SCORCHED_DESERT,
        SUBURBAN_RUINS, DOWNTOWN_HIGHWAY, ABANDONED_MALL, HARBOR_VILLAGE, MOUNTAIN_HAMLET,
        FARMSTEAD_VALLEY, SWAMP_WOODLANDS, REDWOOD_CANYON, ROCKY_GORGE, HIGHLAND_PASS,
        OASIS_OUTPOST, CANYON_HIGHWAY, FROZEN_LAKE, GLACIER_BUNKER, SUNSET_BEACH,
        COASTAL_DOCKS, LIGHTHOUSE_COVE, RAIL_DEPOT, POWER_PLANT, AIRFIELD_DELTA
    }

    [Serializable]
    public class CharacterPresetData
    {
        public string id = "FARES_TACTICAL";
        public string displayNameEn = "Fares";
        public string displayNameAr = "Fares";
        public string roleEn = "Pro Soldier";
        public bool isFemale;
        public bool isHeavy;
        public float baseSpeed = 6.4f;
        public float bonusHp = 0f;
        public Color jacketTint = new Color(0.26f, 0.33f, 0.38f);
        public string modelAssetPath = "Assets/Models/Characters/survivor_male_tactical.obj";
        public GameObject characterPrefab;
        public Sprite portraitSprite;
    }

    [Serializable]
    public class WeaponSpecData
    {
        public string id = "RED9";
        public string nameEn = "Red9 Pistol";
        public string nameAr = "Red9";
        public WeaponCategory category = WeaponCategory.Pistol;
        public int priceCash;
        public float baseDamage = 28f;
        public float fireRate = 4.5f;
        public int magSize = 15;
        public float reloadSeconds = 1.4f;
        public float range = 65f;
        public string modelAssetPath = "Assets/Models/Weapons/wpn_pistol_red9.obj";
        public GameObject weaponPrefab;
    }

    [Serializable]
    public class EquipmentSpecData
    {
        public string id;
        public string nameEn;
        public string slot;
        public int priceCash;
        public float bonusHp;
        public float damageReduction;
        public float reloadBonus;
        public float speedBonus;
    }

    [Serializable]
    public class ZombieVariantData
    {
        public string variantId = "ZVAR_001";
        public ZombieArchetype archetype = ZombieArchetype.NORMAL;
        public string nameEn = "Street Walker";
        public string nameAr = "Walker";
        public float hpMultiplier = 1f;
        public float speedMultiplier = 1f;
        public float damageMultiplier = 1f;
        public float scale = 1f;
        public Color skinTint = new Color(0.44f, 0.50f, 0.36f);
        public Color eyeGlow = Color.yellow;
        public string modelAssetPath = "Assets/Models/Zombies/zombie_walker.obj";
        public GameObject modelPrefab;
    }

    [Serializable]
    public class WeaponUpgradeEntry
    {
        public string weaponId;
        public int damageLevel = 1;
        public int fireRateLevel = 1;
        public int magSizeLevel = 1;
        public int reloadLevel = 1;
    }

    [Serializable]
    public class AmmoEntry
    {
        public string weaponId;
        public int count;
    }

    [Serializable]
    public class QuestSpecData
    {
        public string questId;
        public string titleEn;
        public string titleAr;
        public string titleFr;
        public bool isSideQuest;
        public int targetCount;
        public int currentCount;
        public int rewardCash;
        public int rewardGems;
        public bool completed;
        public bool rewardClaimed;
    }

    [Serializable]
    public class PlayerSaveProfile
    {
        public string userId = "offline_local";
        public string playerId = "PLR-LOCAL";
        public string displayName = "Survivor";
        public string languageCode = "ar";
        public string selectedCharacter = "FARES_TACTICAL";
        public long cash = 350;
        public long gems = 8;
        public long scrap = 6;
        public long gunpowder = 4;
        public long herbs = 4;
        public long electronics = 2;
        public long rareParts = 1;
        public int medkits = 3;
        public int grenades = 2;
        public int foodRations = 3;
        public int waterBottles = 3;
        public float hunger = 100f;
        public float thirst = 100f;
        public float energy = 100f;
        public float stamina = 100f;
        public int totalKills = 0;
        public int highestStage = 1;
        public List<int> clearedStages = new List<int>();
        public List<int> claimedStageRewardIds = new List<int>();
        public List<string> completedQuestIds = new List<string>();
        public List<string> ownedWeapons = new List<string> { "RED9" };
        public List<string> ownedEquipment = new List<string>();
        public List<string> unlockedAchievements = new List<string>();
        public string equippedWeapon = "RED9";
        public string secondaryWeapon = "RED9";
        public string equippedHelmet = "";
        public string equippedArmor = "";
        public string equippedUtility = "";
        public List<WeaponUpgradeEntry> weaponUpgrades = new List<WeaponUpgradeEntry>();
        public List<AmmoEntry> ammoReserve = new List<AmmoEntry>();
        public List<string> processedTxIds = new List<string>();
        public GraphicsTier graphicsTier = GraphicsTier.Medium;
        public int targetFps = 60;
        public int armoryLevel = 1;
        public int medBayLevel = 1;
        public int watchtowerLevel = 1;
        public int generatorLevel = 1;
    }
}
