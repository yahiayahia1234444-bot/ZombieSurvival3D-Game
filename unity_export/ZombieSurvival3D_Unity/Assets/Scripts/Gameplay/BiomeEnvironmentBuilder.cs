using System.Collections.Generic;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>Builds all 30 distinct 3D environments at runtime using real multi-part prefabs and PBR ground materials (no cubes).</summary>
    public class BiomeEnvironmentBuilder : MonoBehaviour
    {
        public GameObject[] buildingPrefabs;
        public GameObject[] propPrefabs;
        public GameObject[] treePrefabs;
        public Material[] groundMaterials;
        public Renderer groundRenderer;
        public Light sunLight;

        private readonly List<GameObject> _spawned = new List<GameObject>();

        public void BuildZone(ZoneId zoneId, int seed)
        {
            ClearZone();
            var spec = ZoneCatalog.ForZone(zoneId);
            RenderSettings.fog = true;
            RenderSettings.fogMode = FogMode.ExponentialSquared;
            RenderSettings.fogColor = spec.fogColor;
            RenderSettings.fogDensity = spec.fogDensity;

            if (groundRenderer != null && groundMaterials != null)
            {
                foreach (var mat in groundMaterials)
                {
                    if (mat != null && mat.name == spec.groundMaterialName)
                    {
                        groundRenderer.sharedMaterial = mat;
                        break;
                    }
                }
            }

            if (sunLight != null)
            {
                sunLight.color = spec.sunColor;
                sunLight.intensity = spec.sunIntensity;
            }

            var rng = new System.Random(seed + (int)zoneId * 97);
            SpawnRing(FilterByPaths(buildingPrefabs, spec.buildingPrefabs), 6, 26f, 44f, rng);
            SpawnRing(FilterByPaths(propPrefabs, spec.propPrefabs), 10, 10f, 34f, rng);
            if (!string.IsNullOrEmpty(spec.treePrefab))
                SpawnRing(FilterByPaths(treePrefabs, new[] { spec.treePrefab }), 12, 16f, 50f, rng);
        }

        private void ClearZone()
        {
            for (int i = 0; i < _spawned.Count; i++)
                if (_spawned[i] != null) Destroy(_spawned[i]);
            _spawned.Clear();
        }

        private static GameObject[] FilterByPaths(GameObject[] pool, string[] assetPaths)
        {
            if (pool == null || pool.Length == 0 || assetPaths == null || assetPaths.Length == 0) return pool;
            var matches = new List<GameObject>();
            foreach (var p in pool)
            {
                if (p == null) continue;
                foreach (var ap in assetPaths)
                {
                    if (string.IsNullOrEmpty(ap)) continue;
                    string baseName = System.IO.Path.GetFileNameWithoutExtension(ap);
                    if (p.name.Contains(baseName)) { matches.Add(p); break; }
                }
            }
            return matches.Count > 0 ? matches.ToArray() : pool;
        }

        private void SpawnRing(GameObject[] pool, int count, float minR, float maxR, System.Random rng)
        {
            if (pool == null || pool.Length == 0) return;
            for (int i = 0; i < count; i++)
            {
                float ang = (i / (float)count) * Mathf.PI * 2f + (float)rng.NextDouble() * 0.35f;
                float dist = minR + (float)rng.NextDouble() * (maxR - minR);
                Vector3 pos = new Vector3(Mathf.Cos(ang) * dist, 0f, Mathf.Sin(ang) * dist);
                var p = pool[rng.Next(pool.Length)];
                if (p == null) continue;
                var go = Instantiate(p, pos, Quaternion.Euler(0f, (float)rng.NextDouble() * 360f, 0f), transform);
                go.name = $"{p.name}_{i}";
                _spawned.Add(go);
            }
        }
    }
}
