using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    [Serializable]
    public class ZoneSpec
    {
        public ZoneId id;
        public string nameEn;
        public string groundMaterialName;
        public WeatherKind weather;
        public Color fogColor;
        public float fogDensity;
        public Color sunColor;
        public float sunIntensity;
        public string[] buildingPrefabs;
        public string[] propPrefabs;
        public string treePrefab;
    }

    /// <summary>Complete 30-zone environment definitions using real multi-part 3D OBJ models (no primitive cubes).</summary>
    public static class ZoneCatalog
    {
        private const string City = "Assets/Models/Environment/building_city_ruin.obj";
        private const string Bunker = "Assets/Models/Environment/building_bunker_b1.obj";
        private const string Hospital = "Assets/Models/Environment/building_hospital_wing.obj";
        private const string Cottage = "Assets/Models/Environment/building_village_cottage.obj";
        private const string Hangar = "Assets/Models/Environment/building_airport_hangar.obj";
        private const string Pine = "Assets/Models/Environment/prop_pine_tree.obj";
        private const string Palm = "Assets/Models/Environment/prop_palm_tree.obj";
        private const string Cactus = "Assets/Models/Environment/prop_cactus_rock.obj";
        private const string Container = "Assets/Models/Environment/prop_cargo_container.obj";
        private const string Van = "Assets/Models/Environment/prop_abandoned_van.obj";
        private const string Tower = "Assets/Models/Environment/prop_watchtower.obj";
        private const string Radar = "Assets/Models/Environment/prop_radar_tower.obj";
        private const string Heli = "Assets/Models/Environment/prop_helicopter_wreck.obj";
        private const string Pylon = "Assets/Models/Environment/prop_power_pylon.obj";
        private const string Rail = "Assets/Models/Environment/prop_rail_car.obj";
        private const string Tent = "Assets/Models/Environment/prop_tent_medical.obj";
        private const string Cryo = "Assets/Models/Environment/prop_lab_cryotank.obj";
        private const string Barrier = "Assets/Models/Environment/prop_road_barrier.obj";
        private const string Sandbag = "Assets/Models/Environment/prop_sandbag_barricade.obj";
        private const string Lamp = "Assets/Models/Environment/prop_streetlamp.obj";
        private const string Barrel = "Assets/Models/Environment/prop_oil_barrel.obj";

        public static List<ZoneSpec> BuildAll30()
        {
            var list = new List<ZoneSpec>(30);
            foreach (ZoneId z in Enum.GetValues(typeof(ZoneId)))
                list.Add(ForZone(z));
            return list;
        }

        public static ZoneSpec ForZone(ZoneId z)
        {
            switch (z)
            {
                case ZoneId.AIRFIELD_DELTA:
                    return Make(z, "Airport Airfield Delta", "Mat_airport_tarmac", WeatherKind.Fog, new Color(0.50f,0.56f,0.62f), 0.008f, new Color(0.96f,0.92f,0.84f), 1.25f, new[]{Hangar, Bunker}, new[]{Radar, Heli, Barrier, Van, Barrel}, "");
                case ZoneId.ABANDONED_HOSPITAL:
                    return Make(z, "Abandoned Hospital", "Mat_hospital_tile", WeatherKind.Rain, new Color(0.42f,0.48f,0.52f), 0.011f, new Color(0.88f,0.94f,1.0f), 1.15f, new[]{Hospital, City}, new[]{Tent, Van, Barrier, Lamp}, Pine);
                case ZoneId.ABANDONED_CITY:
                case ZoneId.SUBURBAN_RUINS:
                case ZoneId.DOWNTOWN_HIGHWAY:
                case ZoneId.ABANDONED_MALL:
                    return Make(z, z.ToString().Replace('_',' '), "Mat_asphalt", WeatherKind.Rain, new Color(0.32f,0.38f,0.46f), 0.011f, new Color(0.94f,0.90f,0.82f), 1.2f, new[]{City}, new[]{Van, Barrier, Lamp, Sandbag, Barrel}, Pine);
                case ZoneId.DARK_FOREST:
                case ZoneId.SWAMP_WOODLANDS:
                case ZoneId.REDWOOD_CANYON:
                    return Make(z, z.ToString().Replace('_',' '), "Mat_forest_moss", WeatherKind.Spores, new Color(0.10f,0.18f,0.20f), 0.015f, new Color(0.68f,0.82f,0.96f), 0.85f, new[]{Cottage}, new[]{Tower, Tent, Barrel}, Pine);
                case ZoneId.SECRET_LAB:
                    return Make(z, "Secret Bio Lab", "Mat_hospital_tile", WeatherKind.Spores, new Color(0.05f,0.16f,0.24f), 0.016f, new Color(0.45f,0.88f,1.0f), 0.9f, new[]{Bunker, Hospital}, new[]{Cryo, Container, Barrier}, "");
                case ZoneId.MILITARY_BASE:
                    return Make(z, "Military Base", "Mat_concrete", WeatherKind.Clear, new Color(0.44f,0.46f,0.46f), 0.009f, new Color(1.0f,0.94f,0.82f), 1.3f, new[]{Bunker, Hangar}, new[]{Tower, Heli, Sandbag, Radar}, "");
                case ZoneId.SNOW_MOUNTAINS:
                case ZoneId.FROZEN_LAKE:
                case ZoneId.GLACIER_BUNKER:
                    return Make(z, z.ToString().Replace('_',' '), "Mat_snow", WeatherKind.Snow, new Color(0.66f,0.76f,0.86f), 0.012f, new Color(0.92f,0.96f,1.0f), 1.25f, new[]{Bunker, Cottage}, new[]{Tower, Container, Radar, Barrel}, Pine);
                case ZoneId.SCORCHED_DESERT:
                case ZoneId.OASIS_OUTPOST:
                case ZoneId.CANYON_HIGHWAY:
                case ZoneId.ROCKY_GORGE:
                    return Make(z, z.ToString().Replace('_',' '), "Mat_desert_sand", WeatherKind.Sandstorm, new Color(0.76f,0.58f,0.36f), 0.012f, new Color(1.0f,0.86f,0.62f), 1.35f, new[]{Cottage, Bunker}, new[]{Cactus, Sandbag, Van, Barrel}, Palm);
                case ZoneId.SUNSET_BEACH:
                case ZoneId.COASTAL_DOCKS:
                case ZoneId.LIGHTHOUSE_COVE:
                case ZoneId.HARBOR_VILLAGE:
                    return Make(z, z.ToString().Replace('_',' '), "Mat_asphalt", WeatherKind.Fog, new Color(0.64f,0.52f,0.46f), 0.009f, new Color(1.0f,0.76f,0.54f), 1.15f, new[]{Hangar, Cottage}, new[]{Container, Tower, Lamp, Barrel}, Palm);
                case ZoneId.RAIL_DEPOT:
                    return Make(z, "Rail Depot", "Mat_concrete", WeatherKind.Ash, new Color(0.38f,0.34f,0.32f), 0.011f, new Color(0.95f,0.80f,0.64f), 1.1f, new[]{Hangar, City}, new[]{Rail, Container, Pylon, Barrier}, "");
                case ZoneId.POWER_PLANT:
                case ZoneId.INDUSTRIAL_ZONE:
                case ZoneId.RESTRICTED_AREA:
                    return Make(z, z.ToString().Replace('_',' '), "Mat_metal_rusted", WeatherKind.Ash, new Color(0.36f,0.22f,0.20f), 0.013f, new Color(1.0f,0.62f,0.46f), 1.1f, new[]{Hangar, Bunker}, new[]{Pylon, Container, Barrel, Cryo, Barrier}, "");
                default: // Village, Hamlet, Farmstead, Highland
                    return Make(z, z.ToString().Replace('_',' '), "Mat_forest_moss", WeatherKind.Clear, new Color(0.50f,0.44f,0.34f), 0.009f, new Color(1.0f,0.86f,0.64f), 1.2f, new[]{Cottage}, new[]{Tower, Van, Sandbag, Barrel}, Pine);
            }
        }

        private static ZoneSpec Make(ZoneId id, string name, string mat, WeatherKind w, Color fog, float dens, Color sun, float intensity, string[] blds, string[] props, string tree) =>
            new ZoneSpec { id=id, nameEn=name, groundMaterialName=mat, weather=w, fogColor=fog, fogDensity=dens, sunColor=sun, sunIntensity=intensity, buildingPrefabs=blds, propPrefabs=props, treePrefab=tree };
    }
}
