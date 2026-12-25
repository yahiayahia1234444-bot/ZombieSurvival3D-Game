using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>All 15 original Android characters preserved with exact IDs + 5 new bonus survivors (20 total).</summary>
    public static class CharacterCatalog
    {
        public static List<CharacterPresetData> BuildAll20()
        {
            const string male = "Assets/Models/Characters/survivor_male_tactical.obj";
            const string female = "Assets/Models/Characters/survivor_female_ranger.obj";
            const string heavy = "Assets/Models/Characters/survivor_heavy_juggernaut.obj";
            const string medic = "Assets/Models/Characters/survivor_medic_field.obj";
            const string desert = "Assets/Models/Characters/survivor_desert_raider.obj";

            return new List<CharacterPresetData>
            {
                // Original 15 (IDs preserved 1:1)
                new CharacterPresetData { id="FARES_TACTICAL", displayNameEn="Fares", displayNameAr="فارس", roleEn="Pro Soldier", modelAssetPath=male, jacketTint=new Color(0.26f,0.33f,0.38f) },
                new CharacterPresetData { id="KAREEM_SWAT", displayNameEn="Kareem", displayNameAr="كريم", roleEn="Squad Leader", modelAssetPath=heavy, isHeavy=true, bonusHp=15f, jacketTint=new Color(0.24f,0.29f,0.21f) },
                new CharacterPresetData { id="OMAR_SCOUT", displayNameEn="Omar", displayNameAr="عمر", roleEn="Special Ops", modelAssetPath=male, baseSpeed=6.9f, jacketTint=new Color(0.12f,0.12f,0.14f) },
                new CharacterPresetData { id="TARIQ_MEDIC", displayNameEn="Tariq", displayNameAr="طارق", roleEn="Field Medic", modelAssetPath=medic, bonusHp=12f, jacketTint=new Color(0.76f,0.80f,0.82f) },
                new CharacterPresetData { id="YOUSSEF_ENGINEER", displayNameEn="Youssef", displayNameAr="يوسف", roleEn="Combat Engineer", modelAssetPath=male, jacketTint=new Color(0.71f,0.45f,0.16f) },
                new CharacterPresetData { id="RAMI_SNIPER", displayNameEn="Rami", displayNameAr="رامي", roleEn="Desert Sniper", modelAssetPath=desert, jacketTint=new Color(0.55f,0.45f,0.32f) },
                new CharacterPresetData { id="ZAYD_HEAVY", displayNameEn="Zayd", displayNameAr="زيد", roleEn="Juggernaut", modelAssetPath=heavy, isHeavy=true, bonusHp=30f, baseSpeed=5.9f, jacketTint=new Color(0.22f,0.26f,0.30f) },
                new CharacterPresetData { id="HASSAN_DESERT", displayNameEn="Hassan", displayNameAr="حسن", roleEn="Dune Raider", modelAssetPath=desert, jacketTint=new Color(0.49f,0.29f,0.20f) },
                new CharacterPresetData { id="SALMA_SURVIVOR", displayNameEn="Salma", displayNameAr="سلمى", roleEn="Explorer", isFemale=true, modelAssetPath=female, baseSpeed=6.7f, jacketTint=new Color(0.42f,0.48f,0.36f) },
                new CharacterPresetData { id="NADA_RECON", displayNameEn="Nada", displayNameAr="ندى", roleEn="Assault Soldier", isFemale=true, modelAssetPath=female, jacketTint=new Color(0.30f,0.35f,0.27f) },
                new CharacterPresetData { id="CYBER_VANGUARD", displayNameEn="Layla", displayNameAr="ليلى", roleEn="Weapons Expert", isFemale=true, modelAssetPath=female, jacketTint=new Color(0.55f,0.18f,0.35f) },
                new CharacterPresetData { id="AMIRA_SCIENTIST", displayNameEn="Amira", displayNameAr="أميرة", roleEn="Bio Scientist", isFemale=true, modelAssetPath=medic, jacketTint=new Color(0.16f,0.49f,0.48f) },
                new CharacterPresetData { id="RIMA_WINTER", displayNameEn="Rima", displayNameAr="ريما", roleEn="Arctic Ranger", isFemale=true, modelAssetPath=female, jacketTint=new Color(0.42f,0.56f,0.66f) },
                new CharacterPresetData { id="DANA_SHADOW", displayNameEn="Dana", displayNameAr="دانا", roleEn="Shadow Stealth", isFemale=true, modelAssetPath=female, baseSpeed=7.0f, jacketTint=new Color(0.21f,0.14f,0.29f) },
                new CharacterPresetData { id="YASMIN_CAPTAIN", displayNameEn="Yasmin", displayNameAr="ياسمين", roleEn="Elite Captain", isFemale=true, modelAssetPath=female, bonusHp=12f, jacketTint=new Color(0.48f,0.15f,0.20f) },
                // 5 new characters
                new CharacterPresetData { id="BILAL_PILOT", displayNameEn="Bilal", displayNameAr="بلال", roleEn="Airfield Pilot", modelAssetPath=male, baseSpeed=6.6f, jacketTint=new Color(0.30f,0.38f,0.28f) },
                new CharacterPresetData { id="FARAH_BIOCHEM", displayNameEn="Farah", displayNameAr="فرح", roleEn="Lab Specialist", isFemale=true, modelAssetPath=medic, bonusHp=10f, jacketTint=new Color(0.70f,0.78f,0.82f) },
                new CharacterPresetData { id="ADEL_BREACHER", displayNameEn="Adel", displayNameAr="عادل", roleEn="Heavy Breacher", modelAssetPath=heavy, isHeavy=true, bonusHp=25f, jacketTint=new Color(0.18f,0.20f,0.22f) },
                new CharacterPresetData { id="NOUR_SHARPSHOOTER", displayNameEn="Nour", displayNameAr="نور", roleEn="Recon Marksman", isFemale=true, modelAssetPath=desert, baseSpeed=6.8f, jacketTint=new Color(0.62f,0.52f,0.38f) },
                new CharacterPresetData { id="SAMI_HAZMAT", displayNameEn="Sami", displayNameAr="سامي", roleEn="Quarantine Unit", modelAssetPath=medic, bonusHp=18f, jacketTint=new Color(0.84f,0.72f,0.14f) }
            };
        }

        // Backwards-compatible alias for any callers expecting BuildAll15()
        public static List<CharacterPresetData> BuildAll15() => BuildAll20().GetRange(0, 15);
        public static CharacterPresetData FindById(string id) => BuildAll20().Find(c => c.id == id) ?? BuildAll20()[0];
    }
}
