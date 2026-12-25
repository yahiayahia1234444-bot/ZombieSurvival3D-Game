using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>Opens the physical 3D Crate_Lid mesh when opened via idempotent CrateSystem.</summary>
    public class CrateLidAnimator : MonoBehaviour
    {
        public int crateId;
        public float openAngle = -105f;
        private Transform _lid;
        private bool _opened;
        private float _openT;

        private void Awake()
        {
            foreach (Transform t in GetComponentsInChildren<Transform>())
            {
                if (t.name == "Crate_Lid") { _lid = t; break; }
            }
        }

        public bool InteractOpen(CrateSystem crateSystem, int stageNumber)
        {
            if (_opened || crateSystem == null) return false;
            if (crateSystem.TryOpenCrate(crateId, stageNumber))
            {
                _opened = true;
                return true;
            }
            return false;
        }

        private void Update()
        {
            if (!_opened || _lid == null) return;
            _openT = Mathf.Clamp01(_openT + Time.deltaTime * 3.2f);
            _lid.localRotation = Quaternion.Euler(openAngle * _openT, 0f, 0f);
        }
    }
}
