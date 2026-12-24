using UnityEditor;
using UnityEngine;
using ZombieSurvival3D.Core;

public class CharacterEditorWindow : EditorWindow
{
    private CharacterPresetData _draft = new CharacterPresetData();

    [MenuItem("Window/Zombie Survival/Character Editor")]
    public static void ShowWindow() => GetWindow<CharacterEditorWindow>("Character Editor");

    private void OnGUI()
    {
        GUILayout.Label("Visual Survivor Character Editor", EditorStyles.boldLabel);
        _draft.id = EditorGUILayout.TextField("Character ID", _draft.id);
        _draft.displayNameEn = EditorGUILayout.TextField("Name (EN)", _draft.displayNameEn);
        _draft.displayNameAr = EditorGUILayout.TextField("Name (AR)", _draft.displayNameAr);
        _draft.isFemale = EditorGUILayout.Toggle("Female Model", _draft.isFemale);
        _draft.baseSpeed = EditorGUILayout.Slider("Move Speed", _draft.baseSpeed, 4f, 10f);
        _draft.bonusHp = EditorGUILayout.Slider("Bonus HP", _draft.bonusHp, 0f, 100f);
        _draft.jacketTint = EditorGUILayout.ColorField("Outfit Tint", _draft.jacketTint);
        _draft.characterPrefab = (GameObject)EditorGUILayout.ObjectField("3D Model / Prefab (FBX/GLB)", _draft.characterPrefab, typeof(GameObject), false);
        _draft.portraitSprite = (Sprite)EditorGUILayout.ObjectField("Portrait Sprite (2D)", _draft.portraitSprite, typeof(Sprite), false);

        if (GUILayout.Button("Save Character JSON to Assets/Settings"))
        {
            string path = $"Assets/Settings/char_{_draft.id}.json";
            System.IO.File.WriteAllText(path, JsonUtility.ToJson(_draft, true));
            AssetDatabase.Refresh();
            Debug.Log("Saved character preset: " + path);
        }
    }
}
