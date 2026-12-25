using System.Collections.Generic;

namespace ZombieSurvival3D.Core
{
    /// <summary>Exact 50 weapon IDs + 21 equipment items ported 1:1 from Android.</summary>
    public static class WeaponCatalog
    {
        private static readonly string[] AllWeaponIds = {
            "RED9","SMG","SHOTGUN","MAGNUM","ASSAULT_RIFLE","TACTICAL_SHOTGUN","MACHINE_GUN","SNIPER","PLASMA_RIFLE","BAZOOKA",
            "GLOCK_19","BERETTA_M9","USP_TACTICAL","P226_VIPER","DESERT_EAGLE","DUAL_HAWK","UZI_PRO","MP5_K","UMP_45","BIZON_PP",
            "P90_CORPS","SCORPION_EVO","VECTOR_45","AK_47","FAMAS_G2","AK_74M","GALIL_ACE","AUG_A3","G36_COMBAT","HK_416",
            "SCAR_H","GROZA_X","KAR98K","DRAGUNOV_SVD","VSS_VINTOREZ","AWM_ARCTIC","BARRETT_M82","DOUBLE_BARREL","BENELLI_M4","SPAS_12",
            "AA_12","PKM_HEAVY","M249_SAW","GRENADE_LAUNCHER","MINIGUN_X","CROSSBOW_TACTICAL","CRYO_BLASTER","FLAME_PULSE","TESLA_CARBINE","RAILGUN_MK2"
        };

        private static readonly string[] AllEquipmentIds = {
            "SCOUT_HELMET","SWAT_HELMET","TITAN_HELMET","KEVLAR_VEST","MILITARY_PLATE","EXO_ARMOR",
            "UTILITY_POUCH","FIELD_RUCKSACK","TRAUMA_KIT","NANO_MED_RIG","HYDRATION_PACK","SURVIVAL_RATION_BELT",
            "RECON_COMPASS","HAZARD_FILTER","FAST_MAG_RIG","TACTICAL_GLOVES","SQUAD_RADIO","ENGINEER_TOOLKIT",
            "COMBAT_BOOTS","ASSAULT_GREAVES","RIOT_SHIELD_RIG"
        };

        public static List<WeaponSpecData> BuildAll50()
        {
            var list = new List<WeaponSpecData>(AllWeaponIds.Length);
            for (int i = 0; i < AllWeaponIds.Length; i++)
            {
                string id = AllWeaponIds[i];
                WeaponCategory cat = InferCategory(id);
                string model = ModelPathForWeapon(id, cat);
                list.Add(new WeaponSpecData
                {
                    id = id,
                    nameEn = id.Replace('_', ' '),
                    nameAr = id.Replace('_', ' '),
                    category = cat,
                    priceCash = i == 0 ? 0 : 120 + i * 85,
                    baseDamage = cat == WeaponCategory.Sniper || cat == WeaponCategory.Heavy ? 95f + i * 2f : 24f + i * 2.2f,
                    fireRate = cat == WeaponCategory.SMG ? 11.5f : (cat == WeaponCategory.Rifle ? 7.2f : (cat == WeaponCategory.Sniper ? 1.0f : 3.2f)),
                    magSize = cat == WeaponCategory.Shotgun ? 8 : (cat == WeaponCategory.SMG ? 32 : (cat == WeaponCategory.Heavy ? 4 : 18)),
                    reloadSeconds = cat == WeaponCategory.Sniper || cat == WeaponCategory.Heavy ? 2.4f : 1.45f,
                    range = cat == WeaponCategory.Shotgun ? 24f : (cat == WeaponCategory.Sniper ? 130f : 72f),
                    modelAssetPath = model
                });
            }
            return list;
        }

        public static List<EquipmentSpecData> BuildAll21Equipment()
        {
            var list = new List<EquipmentSpecData>(AllEquipmentIds.Length);
            for (int i = 0; i < AllEquipmentIds.Length; i++)
            {
                string id = AllEquipmentIds[i];
                string slot = i < 3 ? "HELMET" : (i < 6 ? "ARMOR" : "UTILITY");
                list.Add(new EquipmentSpecData
                {
                    id = id,
                    nameEn = id.Replace('_', ' '),
                    slot = slot,
                    priceCash = 180 + i * 65,
                    bonusHp = slot == "ARMOR" ? 20f + i * 6f : (slot == "HELMET" ? 10f + i * 4f : 0f),
                    damageReduction = slot == "ARMOR" ? 0.08f + (i % 3) * 0.05f : 0.03f,
                    reloadBonus = slot == "UTILITY" ? 0.05f : 0f,
                    speedBonus = id.Contains("BOOTS") ? 0.12f : 0f
                });
            }
            return list;
        }

        private static WeaponCategory InferCategory(string id)
        {
            if (id.Contains("SMG") || id.Contains("UZI") || id.Contains("MP5") || id.Contains("UMP") || id.Contains("BIZON") || id.Contains("P90") || id.Contains("SCORPION") || id.Contains("VECTOR")) return WeaponCategory.SMG;
            if (id.Contains("SHOTGUN") || id.Contains("BARREL") || id.Contains("BENELLI") || id.Contains("SPAS") || id.Contains("AA_12")) return WeaponCategory.Shotgun;
            if (id.Contains("SNIPER") || id.Contains("KAR98") || id.Contains("DRAGUNOV") || id.Contains("VSS") || id.Contains("AWM") || id.Contains("BARRETT") || id.Contains("CROSSBOW")) return WeaponCategory.Sniper;
            if (id.Contains("BAZOOKA") || id.Contains("LAUNCHER") || id.Contains("MINIGUN") || id.Contains("PKM") || id.Contains("M249")) return WeaponCategory.Heavy;
            if (id.Contains("PLASMA") || id.Contains("CRYO") || id.Contains("FLAME") || id.Contains("TESLA") || id.Contains("RAILGUN")) return WeaponCategory.Energy;
            if (id.Contains("RED9") || id.Contains("GLOCK") || id.Contains("BERETTA") || id.Contains("USP") || id.Contains("P226") || id.Contains("DESERT") || id.Contains("MAGNUM") || id.Contains("HAWK")) return WeaponCategory.Pistol;
            return WeaponCategory.Rifle;
        }

        private static string ModelPathForWeapon(string id, WeaponCategory c)
        {
            if (id.Contains("MINIGUN") || id.Contains("PKM") || id.Contains("M249")) return "Assets/Models/Weapons/wpn_minigun_heavy.obj";
            switch (c)
            {
                case WeaponCategory.Pistol: return "Assets/Models/Weapons/wpn_pistol_red9.obj";
                case WeaponCategory.SMG: return "Assets/Models/Weapons/wpn_smg_mp5.obj";
                case WeaponCategory.Shotgun: return "Assets/Models/Weapons/wpn_shotgun_tactical.obj";
                case WeaponCategory.Sniper: return "Assets/Models/Weapons/wpn_sniper_awm.obj";
                case WeaponCategory.Heavy: return "Assets/Models/Weapons/wpn_heavy_bazooka.obj";
                case WeaponCategory.Energy: return "Assets/Models/Weapons/wpn_plasma_rifle.obj";
                default: return "Assets/Models/Weapons/wpn_rifle_ak47.obj";
            }
        }
    }
}
