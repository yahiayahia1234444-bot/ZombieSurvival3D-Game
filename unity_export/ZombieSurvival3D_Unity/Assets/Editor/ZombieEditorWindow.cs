using System.Collections.Generic;
using UnityEditor;
using UnityEngine;
using ZombieSurvival3D.Core;

public class ZombieEditorWindow : EditorWindow
{
    private List<ZombieVariantData> _variants;
    private int _selectedIndex;
    private Vector2 _scroll;

    [MenuItem("Window/Zombie Survival/Zombie Editor")]
    public static void ShowWindow() => GetWindow<ZombieEditorWindow>("Zombie Editor");

    private void OnEnable() => _variants = ZombieCatalog.BuildAll300();

    private void OnGUI()
    {
        GUILayout.Label($"Zombie Variants Editor ({_variants.Count} variants)", EditorStyles.boldLabel);
        _selectedIndex = EditorGUILayout.IntSlider("Variant Index", _selectedIndex, 0, _variants.Count - 1);
        var z = _variants[_selectedIndex];
        _scroll = EditorGUILayout.BeginScrollView(_scroll);
        z.archetype = (ZombieArchetype)EditorGUILayout.EnumPopup("Archetype", z.archetype);
        z.nameEn = EditorGUILayout.TextField("Name (EN)", z.nameEn);
        z.hpMultiplier = EditorGUILayout.Slider("HP Multiplier", z.hpMultiplier, 0.5f, 5f);
        z.speedMultiplier = EditorGUILayout.Slider("Speed Multiplier", z.speedMultiplier, 0.5f, 3f);
        z.scale = EditorGUILayout.Slider("Scale", z.scale, 0.6f, 3.0f);
        z.skinTint = EditorGUILayout.ColorField("Skin Tint", z.skinTint);
        z.eyeGlow = EditorGUILayout.ColorField("Eye Glow", z.eyeGlow);
        z.modelPrefab = (GameObject)EditorGUILayout.ObjectField("Custom Prefab (FBX/GLB)", z.modelPrefab, typeof(GameObject), false);
        EditorGUILayout.EndScrollView();
    }
}
