using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    public interface IPoolable
    {
        void OnSpawnFromPool();
        void OnReturnToPool();
    }

    /// <summary>
    /// Mobile-optimized zero-GC object pool for zombies, smoke/spark particles, and muzzle flashes.
    /// Significantly reduces GC spikes and instantiation stalls on low-end Android devices.
    /// </summary>
    public class ObjectPoolManager : MonoBehaviour
    {
        private readonly Dictionary<GameObject, Queue<GameObject>> _pools = new Dictionary<GameObject, Queue<GameObject>>();
        private readonly Dictionary<GameObject, GameObject> _instanceToPrefab = new Dictionary<GameObject, GameObject>();

        public int ActiveCount => _instanceToPrefab.Count;

        public void Warmup(GameObject prefab, int count)
        {
            if (prefab == null || count <= 0) return;
            if (!_pools.TryGetValue(prefab, out var q))
            {
                q = new Queue<GameObject>(count);
                _pools[prefab] = q;
            }
            while (q.Count < count)
            {
                var go = Instantiate(prefab, transform);
                go.SetActive(false);
                _instanceToPrefab[go] = prefab;
                q.Enqueue(go);
            }
        }

        public GameObject Spawn(GameObject prefab, Vector3 pos, Quaternion rot)
        {
            if (prefab == null) return null;
            if (!_pools.TryGetValue(prefab, out var q))
            {
                q = new Queue<GameObject>();
                _pools[prefab] = q;
            }

            GameObject go = null;
            while (q.Count > 0 && go == null)
            {
                go = q.Dequeue();
            }

            if (go == null)
            {
                go = Instantiate(prefab, pos, rot, transform);
                _instanceToPrefab[go] = prefab;
            }
            else
            {
                go.transform.SetPositionAndRotation(pos, rot);
                go.SetActive(true);
            }

            var poolables = go.GetComponentsInChildren<IPoolable>(true);
            for (int i = 0; i < poolables.Length; i++) poolables[i].OnSpawnFromPool();
            return go;
        }

        public void Despawn(GameObject instance)
        {
            if (instance == null) return;
            var poolables = instance.GetComponentsInChildren<IPoolable>(true);
            for (int i = 0; i < poolables.Length; i++) poolables[i].OnReturnToPool();
            instance.SetActive(false);
            if (_instanceToPrefab.TryGetValue(instance, out var prefab) && _pools.TryGetValue(prefab, out var q))
            {
                q.Enqueue(instance);
            }
            else
            {
                Destroy(instance);
            }
        }
    }
}
