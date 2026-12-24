using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    public enum GraphicsTier { Low = 0, Medium = 1, High = 2, Ultra = 3 }
    public enum ZombieArchetype { Walker, Fast, Strong, Giant, Spitter, Crawler, Mutant, Armored, Hazard, Biome, Boss }
    public enum LootKind { Ammo, Cash, Grenade, Scrap, Gunpowder, Herbs, Electronics, TreasureChest, RareParts }
    public enum ShelterRoom { Armory, MedBay, Watchtower, Generator }
    public enum GameMode { SoloOffline, SoloOnline, CoopSquad, Pvp1v1, Pvp2v2, Pvp3v3, Pvp4v4 }

    public enum ZoneId
    {
        AbandonedCity, InfectedVillage, DarkForest, MilitaryBase, AbandonedHospital,
        IndustrialZone, ScorchedDesert, CoastalDocks, SnowMountains, AbandonedMall,
        RestrictedArea, UndergroundSubway, RooftopHighway, SwampOutpost, QuarantineCamp
    }

    [Serializable]
    public class CharacterPresetData
    {
        public string id;
        public string displayNameEn;
        public string displayNameAr;
        public bool isFemale;
        public float baseSpeed = 6.2f;
        public float bonusHp = 0f;
        public Color jacketTint = Color.gray;
        public GameObject characterPrefab;
        public Sprite portraitSprite;
    }

    [Serializable]
    public class WeaponSpecData
    {
        public string id;
        public string nameEn;
        public string nameAr;
        public string category;
        public int priceCash;
        public float baseDamage;
        public float fireRate;
        public int magSize;
        public float reloadSeconds;
        public GameObject weaponPrefab;
    }

    [Serializable]
    public class ZombieVariantData
    {
        public string variantId;
        public ZombieArchetype archetype;
        public string nameEn;
        public string nameAr;
        public float hpMultiplier = 1f;
        public float speedMultiplier = 1f;
        public float damageMultiplier = 1f;
        public float scale = 1f;
        public Color skinTint = Color.green;
        public Color eyeGlow = Color.red;
        public GameObject modelPrefab;
    }

    [Serializable]
    public class PlayerSaveProfile
    {
        public string userId = "offline_local";
        public string playerId = "PLR-LOCAL";
        public string displayName = "Survivor";
        public long cash = 250;
        public long gems = 5;
        public int highestStage = 1;
        public List<int> clearedStages = new List<int>();
        public List<string> ownedWeapons = new List<string> { "RED9" };
        public List<string> ownedEquipment = new List<string>();
        public string equippedWeapon = "RED9";
        public List<string> processedTxIds = new List<string>();
        public GraphicsTier graphicsTier = GraphicsTier.Medium;
        public int targetFps = 60;
    }
}
