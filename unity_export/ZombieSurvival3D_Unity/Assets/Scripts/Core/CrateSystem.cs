using System;
using System.Collections.Generic;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>
    /// Thread-safe, idempotent treasure chest system preventing duplicate rewards and double-tap crashes.
    /// Ports the exact Android fix from GameSimulation.interactNearest().
    /// </summary>
    public class CrateSystem : MonoBehaviour
    {
        private readonly object _lock = new object();
        private readonly HashSet<int> _openedCrateIds = new HashSet<int>();
        private bool _isOpening;

        public event Action<int, int, int> OnCrateOpened; // crateId, cashBonus, gemBonus

        public void ResetForStage()
        {
            lock (_lock)
            {
                _openedCrateIds.Clear();
                _isOpening = false;
            }
        }

        public bool TryOpenCrate(int crateId, int stageNumber)
        {
            lock (_lock)
            {
                if (_isOpening || _openedCrateIds.Contains(crateId)) return false;
                _isOpening = true;
                try
                {
                    _openedCrateIds.Add(crateId);
                    CrashDiagnostics.RecordAction($"OPEN_CHEST:{crateId}", stageNumber);
                    int cash = 90 + stageNumber * 5;
                    int gems = 1;
                    OnCrateOpened?.Invoke(crateId, cash, gems);
                    return true;
                }
                catch (Exception ex)
                {
                    CrashDiagnostics.RecordError("OPEN_CHEST", ex);
                    return false;
                }
                finally
                {
                    _isOpening = false;
                }
            }
        }
    }
}
