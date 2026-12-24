using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    public class HudLayoutEditor : MonoBehaviour
    {
        public bool editMode;
        [Range(0.75f, 1.35f)] public float buttonScale = 1.0f;

        public void SaveButtonOffset(string buttonId, Vector2 offset)
        {
            PlayerPrefs.SetFloat($"hud_{buttonId}_x", offset.x);
            PlayerPrefs.SetFloat($"hud_{buttonId}_y", offset.y);
            PlayerPrefs.Save();
        }

        public Vector2 LoadButtonOffset(string buttonId) =>
            new Vector2(PlayerPrefs.GetFloat($"hud_{buttonId}_x", 0f), PlayerPrefs.GetFloat($"hud_{buttonId}_y", 0f));
    }
}
