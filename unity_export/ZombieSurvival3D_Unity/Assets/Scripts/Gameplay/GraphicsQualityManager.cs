using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.Universal;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class GraphicsQualityManager : MonoBehaviour
    {
        public GraphicsTier currentTier = GraphicsTier.Medium;
        public int targetFps = 60;

        public int GetMaxVisibleZombies()
        {
            switch (currentTier)
            {
                case GraphicsTier.Low: return 8;
                case GraphicsTier.Medium: return 14;
                case GraphicsTier.High: return 22;
                default: return 30;
            }
        }

        public void SetFpsCap(int fps)
        {
            if (fps <= 30) targetFps = 30;
            else if (fps <= 45) targetFps = 45;
            else targetFps = 60;
            Application.targetFrameRate = targetFps;
            QualitySettings.vSyncCount = 0;
        }

        public void Apply(GraphicsTier tier, int fps)
        {
            currentTier = tier;
            SetFpsCap(fps);

            var urp = GraphicsSettings.currentRenderPipeline as UniversalRenderPipelineAsset;
            switch (tier)
            {
                case GraphicsTier.Low:
                    QualitySettings.globalTextureMipmapLimit = 2;
                    QualitySettings.lodBias = 0.65f;
                    QualitySettings.maximumLODLevel = 1;
                    if (urp != null) { urp.renderScale = 0.68f; urp.shadowDistance = 24f; urp.msaaSampleCount = 1; }
                    break;
                case GraphicsTier.Medium:
                    QualitySettings.globalTextureMipmapLimit = 1;
                    QualitySettings.lodBias = 1.0f;
                    QualitySettings.maximumLODLevel = 0;
                    if (urp != null) { urp.renderScale = 0.85f; urp.shadowDistance = 42f; urp.msaaSampleCount = 2; }
                    break;
                case GraphicsTier.High:
                    QualitySettings.globalTextureMipmapLimit = 0;
                    QualitySettings.lodBias = 1.35f;
                    QualitySettings.maximumLODLevel = 0;
                    if (urp != null) { urp.renderScale = 1.0f; urp.shadowDistance = 68f; urp.msaaSampleCount = 4; }
                    break;
                case GraphicsTier.Ultra:
                    QualitySettings.globalTextureMipmapLimit = 0;
                    QualitySettings.lodBias = 1.8f;
                    QualitySettings.maximumLODLevel = 0;
                    if (urp != null) { urp.renderScale = 1.15f; urp.shadowDistance = 95f; urp.msaaSampleCount = 4; }
                    break;
            }
        }

        public void HandleLowMemoryWarning()
        {
            Resources.UnloadUnusedAssets();
            System.GC.Collect();
            if (currentTier > GraphicsTier.Low)
                Apply(currentTier - 1, Mathf.Min(targetFps, 45));
        }

        private void Awake()
        {
            Application.lowMemory += HandleLowMemoryWarning;
        }

        private void OnDestroy()
        {
            Application.lowMemory -= HandleLowMemoryWarning;
        }

        private void Start() => Apply(currentTier, targetFps);
    }
}
