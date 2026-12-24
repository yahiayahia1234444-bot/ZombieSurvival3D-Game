using UnityEditor;
using UnityEngine;
using ZombieSurvival3D.Core;

public class BiomeMapEditorWindow : EditorWindow
{
    private int _stage = 1;

    [MenuItem("Window/Zombie Survival/Map & Biome Editor")]
    public static void ShowWindow() => GetWindow<BiomeMapEditorWindow>("Map & Biome Editor");

    private void OnGUI()
    {
        GUILayout.Label("400-Stage Campaign & Biome Inspector", EditorStyles.boldLabel);
        _stage = EditorGUILayout.IntSlider("Stage Number", _stage, 1, CampaignCatalog.TotalStages);
        var spec = CampaignCatalog.GetStage(_stage);
        EditorGUILayout.LabelField("Zone", spec.zone.ToString());
        EditorGUILayout.LabelField("Boss Stage", spec.isBossStage ? "YES" : "NO");
        EditorGUILayout.LabelField("Waves", spec.totalWaves.ToString());
        EditorGUILayout.LabelField("Zombie Count", spec.zombieCount.ToString());
        EditorGUILayout.LabelField("Time of Day", $"{spec.timeOfDayHours:0.0} h");
        EditorGUILayout.LabelField("Reward Cash / Gems", $"${spec.rewardCash} / {spec.rewardGems}");

        if (GUILayout.Button("Spawn Treasure Crate in Active Scene"))
        {
            var crate = GameObject.CreatePrimitive(PrimitiveType.Cube);
            crate.name = $"TreasureCrate_Stage{_stage}";
            crate.tag = "TreasureChest";
            crate.transform.position = Vector3.up * 0.5f;
            Selection.activeGameObject = crate;
        }
    }
}
