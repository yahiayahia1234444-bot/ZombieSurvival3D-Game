using System.Collections.Generic;

namespace ZombieSurvival3D.Core
{
    public static class WeaponCatalog
    {
        public static List<WeaponSpecData> BuildAll50()
        {
            var list = new List<WeaponSpecData>(50);
            string[] prefixes = { "M9", "AK47", "M4A1", "MP5", "SPAS12", "AWP", "SCAR", "VECTOR", "AUG", "DEAGLE" };
            string[] cats = { "Pistol", "Rifle", "Rifle", "SMG", "Shotgun", "Sniper", "Rifle", "SMG", "Rifle", "Pistol" };
            for (int i = 0; i < 50; i++)
            {
                int baseIdx = i % prefixes.Length;
                int tier = i / prefixes.Length + 1;
                list.Add(new WeaponSpecData
                {
                    id = i == 0 ? "RED9" : $"{prefixes[baseIdx]}_MK{tier}",
                    nameEn = i == 0 ? "Red9 Pistol" : $"{prefixes[baseIdx]} Mk.{tier}",
                    nameAr = i == 0 ? "مسدس Red9" : $"{prefixes[baseIdx]} فئة {tier}",
                    category = cats[baseIdx],
                    priceCash = i == 0 ? 0 : 120 + i * 75,
                    baseDamage = 24f + i * 4.5f,
                    fireRate = cats[baseIdx] == "SMG" ? 11f : (cats[baseIdx] == "Sniper" ? 1.1f : 5.5f),
                    magSize = cats[baseIdx] == "Shotgun" ? 8 : (cats[baseIdx] == "SMG" ? 32 : 16),
                    reloadSeconds = cats[baseIdx] == "Sniper" ? 2.4f : 1.5f
                });
            }
            return list;
        }
    }
}
