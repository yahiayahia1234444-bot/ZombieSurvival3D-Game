using System.IO;
using UnityEditor;
using UnityEngine;
using ZombieSurvival3D.Core;

public class CharacterEditorWindow : EditorWindow
{
    private System.Collections.Generic.List<CharacterPresetData> _presets;
    private int _selected;

    [MenuItem("Window/Zombie Survival/Character Editor")]
    public static void ShowWindow() => GetWindow<CharacterEditorWindow>("Character Editor");

    private void OnGUI()
    {
        if (_presets == null) _presets = CharacterCatalog.BuildAll20();
        GUILayout.Label($"Survivor Editor ({_presets.Count} characters: 15 original + 5 new)", EditorStyles.boldLabel);
        _selected = EditorGUILayout.IntSlider("Character", _selected, 0, _presets.Count - 1);
        var c = _presets[_selected];
        c.id = EditorGUILayout.TextField("ID", c.id);
        c.displayNameEn = EditorGUILayout.TextField("Name (EN)", c.displayNameEn);
        c.displayNameAr = EditorGUILayout.TextField("Name (AR)", c.displayNameAr);
        c.roleEn = EditorGUILayout.TextField("Role", c.roleEn);
        c.isFemale = EditorGUILayout.Toggle("Female", c.isFemale);
        c.baseSpeed = EditorGUILayout.Slider("Move Speed", c.baseSpeed, 4f, 10f);
        c.bonusHp = EditorGUILayout.Slider("Bonus HP", c.bonusHp, 0f, 100f);
        c.jacketTint = EditorGUILayout.ColorField("Outfit Tint", c.jacketTint);
        c.modelAssetPath = EditorGUILayout.TextField("Model Path", c.modelAssetPath);
        c.characterPrefab = (GameObject)EditorGUILayout.ObjectField("Override Prefab", c.characterPrefab, typeof(GameObject), false);
        c.portraitSprite = (Sprite)EditorGUILayout.ObjectField("Portrait (2D)", c.portraitSprite, typeof(Sprite), false);

        if (GUILayout.Button("Save Preset JSON"))
        {
            Directory.CreateDirectory("Assets/Settings");
            string safeId = string.Join("_", c.id.Split(Path.GetInvalidFileNameChars()));
            File.WriteAllText($"Assets/Settings/char_{safeId}.json", JsonUtility.ToJson(c, true));
            AssetDatabase.Refresh();
        }
    }
}
