using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    public static class ZombieCatalog
    {
        public static List<ZombieVariantData> BuildAll300()
        {
            var list = new List<ZombieVariantData>(300);
            var archetypes = (ZombieArchetype[])Enum.GetValues(typeof(ZombieArchetype));
            for (int i = 0; i < 300; i++)
            {
                var arch = archetypes[i % archetypes.Length];
                float hue = (i * 0.037f) % 1f;
                list.Add(new ZombieVariantData
                {
                    variantId = $"ZVAR_{i + 1:000}",
                    archetype = arch,
                    nameEn = $"{arch} Variant #{i + 1}",
                    nameAr = $"{arch} #{i + 1}",
                    hpMultiplier = 0.85f + (i % 7) * 0.14f,
                    speedMultiplier = 0.85f + (i % 5) * 0.08f,
                    damageMultiplier = 0.90f + (i % 6) * 0.10f,
                    scale = arch == ZombieArchetype.Giant ? 1.65f : (arch == ZombieArchetype.Boss ? 2.15f : 0.92f + (i % 4) * 0.08f),
                    skinTint = Color.HSVToRGB(hue, 0.35f, 0.65f),
                    eyeGlow = arch == ZombieArchetype.Boss ? Color.red : Color.yellow
                });
            }
            return list;
        }
    }
}
