using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>350 deterministic zombie variants across 11 original + 2 new archetypes (HAZMAT_RUNNER, COLOSSUS_BOSS).</summary>
    public static class ZombieCatalog
    {
        public static List<ZombieVariantData> BuildAll350()
        {
            var list = new List<ZombieVariantData>(350);
            var archetypes = (ZombieArchetype[])Enum.GetValues(typeof(ZombieArchetype));
            for (int i = 0; i < 350; i++)
            {
                var arch = archetypes[i % archetypes.Length];
                float hue = (i * 0.037f) % 1f;
                float scale = arch == ZombieArchetype.COLOSSUS_BOSS ? 2.25f :
                              arch == ZombieArchetype.BOSS ? 1.85f :
                              arch == ZombieArchetype.GIANT ? 1.48f : (0.94f + (i % 4) * 0.07f);
                list.Add(new ZombieVariantData
                {
                    variantId = $"ZVAR_{i + 1:000}",
                    archetype = arch,
                    nameEn = $"{arch.ToString().Replace('_',' ')} #{i + 1}",
                    nameAr = $"{arch} #{i + 1}",
                    hpMultiplier = arch == ZombieArchetype.COLOSSUS_BOSS ? 4.2f : (0.85f + (i % 7) * 0.14f),
                    speedMultiplier = arch == ZombieArchetype.FAST || arch == ZombieArchetype.HAZMAT_RUNNER ? 1.48f : (0.85f + (i % 5) * 0.08f),
                    damageMultiplier = arch == ZombieArchetype.COLOSSUS_BOSS ? 2.4f : (0.90f + (i % 6) * 0.10f),
                    scale = scale,
                    skinTint = Color.HSVToRGB(hue, 0.32f, 0.62f),
                    eyeGlow = arch == ZombieArchetype.COLOSSUS_BOSS || arch == ZombieArchetype.BOSS ? Color.red : (arch == ZombieArchetype.HAZMAT_RUNNER || arch == ZombieArchetype.MUTANT ? Color.green : Color.yellow),
                    modelAssetPath = ModelPathForArchetype(arch)
                });
            }
            return list;
        }

        public static List<ZombieVariantData> BuildAll300() => BuildAll350().GetRange(0, 300);

        public static string ModelPathForArchetype(ZombieArchetype arch)
        {
            switch (arch)
            {
                case ZombieArchetype.COLOSSUS_BOSS: return "Assets/Models/Zombies/zombie_boss_colossus.obj";
                case ZombieArchetype.BOSS: return "Assets/Models/Zombies/zombie_boss_tyrant.obj";
                case ZombieArchetype.HAZMAT_RUNNER: return "Assets/Models/Zombies/zombie_hazmat_runner.obj";
                case ZombieArchetype.GIANT:
                case ZombieArchetype.STRONG: return "Assets/Models/Zombies/zombie_brute_giant.obj";
                case ZombieArchetype.ARMORED: return "Assets/Models/Zombies/zombie_armored_guard.obj";
                case ZombieArchetype.MUTANT:
                case ZombieArchetype.RANGED:
                case ZombieArchetype.HAZARD: return "Assets/Models/Zombies/zombie_spitter_mutant.obj";
                default: return "Assets/Models/Zombies/zombie_walker.obj";
            }
        }
    }
}
