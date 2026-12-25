using UnityEngine;
using UnityEngine.SceneManagement;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class MainMenuController : MonoBehaviour
    {
        public const string PrefSelectedStageKey = "ZS3D_SelectedStage";
        public string selectedCharacterId = "FARES_TACTICAL";
        public int selectedStage = 1;
        public GraphicsQualityManager graphicsQuality;

        private PlayerSaveProfile _profile;

        private void Awake()
        {
            _profile = InventorySaveStore.Load("offline_local");
            selectedCharacterId = _profile.selectedCharacter;
            selectedStage = Mathf.Clamp(_profile.highestStage, 1, CampaignCatalog.TotalStages);
            PlayerPrefs.SetInt(PrefSelectedStageKey, selectedStage);
            LocalizationSystem.SetLanguage(_profile.languageCode);
            if (graphicsQuality != null) graphicsQuality.Apply(_profile.graphicsTier, _profile.targetFps);
        }

        public void SelectCharacter(string id)
        {
            selectedCharacterId = id;
            if (_profile != null)
            {
                _profile.selectedCharacter = id;
                InventorySaveStore.SaveAtomic(_profile);
            }
        }

        public bool SelectStage(int stageNumber)
        {
            int maxAllowed = _profile != null ? Mathf.Clamp(_profile.highestStage, 1, CampaignCatalog.TotalStages) : 1;
            if (stageNumber < 1 || stageNumber > maxAllowed) return false;
            selectedStage = stageNumber;
            PlayerPrefs.SetInt(PrefSelectedStageKey, selectedStage);
            PlayerPrefs.Save();
            return true;
        }

        public void SelectGraphicsTier(int tierIndex)
        {
            GraphicsTier tier = (GraphicsTier)Mathf.Clamp(tierIndex, 0, 3);
            if (_profile != null)
            {
                _profile.graphicsTier = tier;
                InventorySaveStore.SaveAtomic(_profile);
            }
            if (graphicsQuality != null) graphicsQuality.Apply(tier, _profile != null ? _profile.targetFps : 60);
        }

        public void SelectFpsCap(int fps)
        {
            if (_profile != null)
            {
                _profile.targetFps = fps;
                InventorySaveStore.SaveAtomic(_profile);
            }
            if (graphicsQuality != null) graphicsQuality.SetFpsCap(fps);
        }

        public void SelectLanguage(string langCode)
        {
            LocalizationSystem.SetLanguage(langCode);
            if (_profile != null)
            {
                _profile.languageCode = langCode;
                InventorySaveStore.SaveAtomic(_profile);
            }
        }

        public void PlayStage()
        {
            PlayerPrefs.SetInt(PrefSelectedStageKey, selectedStage);
            PlayerPrefs.Save();
            if (_profile != null) InventorySaveStore.SaveAtomic(_profile);
            SceneManager.LoadScene("Gameplay");
        }

        public void QuitGame() => Application.Quit();
    }
}
