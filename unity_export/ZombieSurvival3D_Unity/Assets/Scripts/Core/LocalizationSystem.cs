using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    public enum GameLanguage { Arabic, English, French }

    /// <summary>
    /// Built-in zero-dependency localization supporting Arabic (RTL), English, and French.
    /// </summary>
    public static class LocalizationSystem
    {
        public static GameLanguage CurrentLanguage { get; private set; } = GameLanguage.Arabic;
        public static bool IsRtl => CurrentLanguage == GameLanguage.Arabic;
        public static event Action<GameLanguage> OnLanguageChanged;

        private struct Entry
        {
            public string Ar, En, Fr;
            public Entry(string ar, string en, string fr) { Ar = ar; En = en; Fr = fr; }
        }

        private static readonly Dictionary<string, Entry> Table = new Dictionary<string, Entry>
        {
            { "title", new Entry("Zombie Survival 3D", "Zombie Survival 3D", "Zombie Survival 3D") },
            { "play", new Entry("ابدأ اللعب", "Play", "Jouer") },
            { "characters", new Entry("الشخصيات", "Characters", "Personnages") },
            { "stages", new Entry("المراحل", "Stages", "Niveaux") },
            { "weapons", new Entry("الأسلحة والمعدات", "Weapons & Gear", "Armes et Equipement") },
            { "shop", new Entry("المتجر والحقيبة", "Shop & Inventory", "Boutique et Inventaire") },
            { "settings", new Entry("الإعدادات", "Settings", "Parametres") },
            { "multiplayer", new Entry("اللعب الجماعي", "Multiplayer", "Multijoueur") },
            { "achievements", new Entry("الإنجازات", "Achievements", "Succes") },
            { "hp", new Entry("الصحة", "HP", "PV") },
            { "stamina", new Entry("التحمل", "Stamina", "Endurance") },
            { "hunger", new Entry("الجوع", "Hunger", "Faim") },
            { "thirst", new Entry("العطش", "Thirst", "Soif") },
            { "energy", new Entry("الطاقة", "Energy", "Energie") },
            { "ammo", new Entry("الذخيرة", "Ammo", "Munitions") },
            { "wave", new Entry("الموجة", "Wave", "Vague") },
            { "stage", new Entry("المرحلة", "Stage", "Niveau") },
            { "stage_cleared", new Entry("تم إكمال المرحلة", "Stage Cleared", "Niveau termine") },
            { "reward_locked", new Entry("تم استلام مكافأة هذه المرحلة مسبقاً", "Stage reward already claimed", "Recompense deja reclamee") },
            { "graphics_low", new Entry("منخفضة", "Low", "Faible") },
            { "graphics_medium", new Entry("متوسطة", "Medium", "Moyen") },
            { "graphics_high", new Entry("عالية", "High", "Eleve") },
            { "graphics_ultra", new Entry("فائقة", "Ultra", "Ultra") },
            { "craft_medkit", new Entry("تصنيع حقيبة إسعاف", "Craft Medkit", "Fabriquer kit soin") },
            { "craft_ammo", new Entry("تصنيع ذخيرة", "Craft Ammo", "Fabriquer munitions") },
            { "craft_grenade", new Entry("تصنيع قنبلة", "Craft Grenade", "Fabriquer grenade") },
            { "quest_main", new Entry("المهمة الرئيسية", "Main Quest", "Quete principale") },
            { "quest_side", new Entry("مهمة جانبية", "Side Quest", "Quete secondaire") },
            { "crate_opened", new Entry("تم فتح صندوق الإمدادات", "Supply Crate Opened", "Caisse ouverte") }
        };

        public static void SetLanguage(string code)
        {
            switch ((code ?? "ar").ToLowerInvariant())
            {
                case "en": CurrentLanguage = GameLanguage.English; break;
                case "fr": CurrentLanguage = GameLanguage.French; break;
                default: CurrentLanguage = GameLanguage.Arabic; break;
            }
            OnLanguageChanged?.Invoke(CurrentLanguage);
        }

        public static string GetCode()
        {
            switch (CurrentLanguage)
            {
                case GameLanguage.English: return "en";
                case GameLanguage.French: return "fr";
                default: return "ar";
            }
        }

        public static string Get(string key)
        {
            if (string.IsNullOrEmpty(key) || !Table.TryGetValue(key, out Entry e)) return key ?? string.Empty;
            switch (CurrentLanguage)
            {
                case GameLanguage.English: return e.En;
                case GameLanguage.French: return e.Fr;
                default: return e.Ar;
            }
        }
    }
}
