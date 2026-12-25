using System.Collections.Generic;
using System.IO;
using UnityEditor;
using UnityEditor.Animations;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.Universal;
using UnityEngine.UI;
using ZombieSurvival3D.Core;
using ZombieSurvival3D.Gameplay;

public class ProjectSetupWizard : EditorWindow
{
    [MenuItem("Window/Zombie Survival/1-Click Setup URP, Scenes & Prefabs")]
    public static void RunFullSetup()
    {
        Directory.CreateDirectory("Assets/Settings");
        Directory.CreateDirectory("Assets/Materials");
        Directory.CreateDirectory("Assets/Prefabs");
        Directory.CreateDirectory("Assets/Prefabs/Weapons");
        Directory.CreateDirectory("Assets/Prefabs/Characters");
        Directory.CreateDirectory("Assets/Prefabs/Zombies");
        Directory.CreateDirectory("Assets/Prefabs/Environment");
        Directory.CreateDirectory("Assets/Animations");

        // 1. URP Pipeline Asset
        const string urpPath = "Assets/Settings/ZombieURP_Pipeline.asset";
        var urp = AssetDatabase.LoadAssetAtPath<UniversalRenderPipelineAsset>(urpPath);
        if (urp == null)
        {
            urp = ScriptableObject.CreateInstance<UniversalRenderPipelineAsset>();
            AssetDatabase.CreateAsset(urp, urpPath);
        }
        GraphicsSettings.defaultRenderPipeline = urp;
        QualitySettings.renderPipeline = urp;

        // 2. AnimatorControllers with Idle / Walk / Run / Attack / Death states
        var survivorCtrl = BuildStateMachine("Assets/Animations/SurvivorAnimator.controller");
        var zombieCtrl = BuildStateMachine("Assets/Animations/ZombieAnimator.controller");

        // 3. All 13 URP/Lit PBR Materials with GPU Instancing enabled
        string[] pbrNames = {
            "asphalt", "concrete", "metal_rusted", "bark", "foliage", "desert_sand",
            "snow", "tactical_fabric", "wood_crate", "airport_tarmac", "forest_moss",
            "industrial_hazard", "hospital_tile"
        };
        var groundMats = new List<Material>();
        Shader urpLit = Shader.Find("Universal Render Pipeline/Lit");
        foreach (string pbr in pbrNames)
        {
            string matPath = $"Assets/Materials/Mat_{pbr}.mat";
            var mat = AssetDatabase.LoadAssetAtPath<Material>(matPath);
            if (mat == null)
            {
                mat = new Material(urpLit);
                var albedo = AssetDatabase.LoadAssetAtPath<Texture2D>($"Assets/Textures/PBR/{pbr}_albedo.png");
                var normal = AssetDatabase.LoadAssetAtPath<Texture2D>($"Assets/Textures/PBR/{pbr}_normal.png");
                if (albedo != null) mat.SetTexture("_BaseMap", albedo);
                if (normal != null) { mat.SetTexture("_BumpMap", normal); mat.EnableKeyword("_NORMALMAP"); }
                mat.enableInstancing = true;
                AssetDatabase.CreateAsset(mat, matPath);
            }
            else if (!mat.enableInstancing)
            {
                mat.enableInstancing = true;
                EditorUtility.SetDirty(mat);
            }
            groundMats.Add(mat);
        }

        // 4. Create ALL 5 Character Prefabs, ALL 7 Zombie Prefabs, ALL 8 Weapon Prefabs, and ALL Environment Prefabs
        string[] charFiles = { "survivor_male_tactical", "survivor_female_ranger", "survivor_heavy_juggernaut", "survivor_medic_field", "survivor_desert_raider" };
        var charPrefabs = new List<GameObject>();
        foreach (var cf in charFiles)
            charPrefabs.Add(CreateModelPrefab($"Assets/Models/Characters/{cf}.obj", $"Assets/Prefabs/Characters/{cf}.prefab", false, survivorCtrl));

        string[] zombieFiles = { "zombie_walker", "zombie_brute_giant", "zombie_armored_guard", "zombie_spitter_mutant", "zombie_boss_tyrant", "zombie_hazmat_runner", "zombie_boss_colossus" };
        var zombiePrefabs = new List<GameObject>();
        foreach (var zf in zombieFiles)
            zombiePrefabs.Add(CreateModelPrefab($"Assets/Models/Zombies/{zf}.obj", $"Assets/Prefabs/Zombies/{zf}.prefab", true, zombieCtrl));

        string[] weaponFiles = { "wpn_pistol_red9", "wpn_rifle_ak47", "wpn_shotgun_tactical", "wpn_smg_mp5", "wpn_sniper_awm", "wpn_heavy_bazooka", "wpn_plasma_rifle", "wpn_minigun_heavy" };
        var weaponPrefabs = new List<GameObject>();
        foreach (var wf in weaponFiles)
            weaponPrefabs.Add(CreateStaticPrefab($"Assets/Models/Weapons/{wf}.obj", $"Assets/Prefabs/Weapons/{wf}.prefab"));

        string[] buildingFiles = { "building_city_ruin", "building_bunker_b1", "building_hospital_wing", "building_village_cottage", "building_airport_hangar" };
        var buildingPrefabs = new List<GameObject>();
        foreach (var bf in buildingFiles)
            buildingPrefabs.Add(CreateStaticPrefab($"Assets/Models/Environment/{bf}.obj", $"Assets/Prefabs/Environment/{bf}.prefab"));

        string[] propFiles = { "prop_cargo_container", "prop_watchtower", "prop_abandoned_van", "prop_sandbag_barricade", "prop_streetlamp", "prop_oil_barrel", "prop_radar_tower", "prop_helicopter_wreck", "prop_cactus_rock", "prop_power_pylon", "prop_rail_car", "prop_tent_medical", "prop_lab_cryotank", "prop_road_barrier" };
        var propPrefabs = new List<GameObject>();
        foreach (var pf in propFiles)
            propPrefabs.Add(CreateStaticPrefab($"Assets/Models/Environment/{pf}.obj", $"Assets/Prefabs/Environment/{pf}.prefab"));

        string[] treeFiles = { "prop_pine_tree", "prop_palm_tree" };
        var treePrefabs = new List<GameObject>();
        foreach (var tf in treeFiles)
            treePrefabs.Add(CreateStaticPrefab($"Assets/Models/Environment/{tf}.obj", $"Assets/Prefabs/Environment/{tf}.prefab"));

        var cratePrefab = CreateCratePrefab("Assets/Models/Environment/prop_treasure_chest.obj", "Assets/Prefabs/TreasureCrate.prefab");

        // 5. Build MainMenu.unity with Canvas & Play Button
        var menuScene = EditorSceneManager.NewScene(NewSceneSetup.DefaultGameObjects, NewSceneMode.Single);
        var menuGo = new GameObject("MainMenuController");
        var mmc = menuGo.AddComponent<MainMenuController>();
        mmc.graphicsQuality = menuGo.AddComponent<GraphicsQualityManager>();
        var menuCanvasGo = new GameObject("MainMenuCanvas", typeof(Canvas), typeof(CanvasScaler), typeof(GraphicRaycaster));
        menuCanvasGo.GetComponent<Canvas>().renderMode = RenderMode.ScreenSpaceOverlay;
        var playBtnGo = new GameObject("PlayButton", typeof(RectTransform), typeof(Image), typeof(Button));
        playBtnGo.transform.SetParent(menuCanvasGo.transform, false);
        playBtnGo.GetComponent<RectTransform>().sizeDelta = new Vector2(240f, 64f);
        UnityEditor.Events.UnityEventTools.AddPersistentListener(playBtnGo.GetComponent<Button>().onClick, mmc.PlayStage);
        EditorSceneManager.SaveScene(menuScene, "Assets/Scenes/MainMenu.unity");

        // 6. Build Gameplay.unity with Airport / Hospital / City / Forest / Desert / Snow showcase
        var scene = EditorSceneManager.NewScene(NewSceneSetup.DefaultGameObjects, NewSceneMode.Single);
        var ground = GameObject.CreatePrimitive(PrimitiveType.Plane);
        ground.name = "Ground_AirportTarmac";
        ground.transform.localScale = new Vector3(14f, 1f, 14f);
        GameObjectUtility.SetStaticEditorFlags(ground, StaticEditorFlags.NavigationStatic | StaticEditorFlags.BatchingStatic);
        if (groundMats.Count > 9) ground.GetComponent<Renderer>().sharedMaterial = groundMats[9];

        PlaceEnvModel("Assets/Models/Environment/building_airport_hangar.obj", new Vector3(0, 0, 38), 180f, true);
        PlaceEnvModel("Assets/Models/Environment/prop_radar_tower.obj", new Vector3(18, 0, 36), 0f, true);
        PlaceEnvModel("Assets/Models/Environment/prop_helicopter_wreck.obj", new Vector3(-12, 0, 22), 35f, false);
        PlaceEnvModel("Assets/Models/Environment/building_city_ruin.obj", new Vector3(-28, 0, 24), 15f, true);
        PlaceEnvModel("Assets/Models/Environment/building_bunker_b1.obj", new Vector3(30, 0, 24), -20f, true);
        PlaceEnvModel("Assets/Models/Environment/building_hospital_wing.obj", new Vector3(-30, 0, -24), 100f, true);
        PlaceEnvModel("Assets/Models/Environment/building_village_cottage.obj", new Vector3(26, 0, -22), 180f, true);

        var probeGo = new GameObject("Global_ReflectionProbe");
        probeGo.transform.position = new Vector3(0f, 6f, 0f);
        var rp = probeGo.AddComponent<ReflectionProbe>();
        rp.size = new Vector3(120f, 40f, 120f);
        rp.mode = ReflectionProbeMode.Baked;

        var playerGo = charPrefabs[0] != null ? (GameObject)PrefabUtility.InstantiatePrefab(charPrefabs[0]) : new GameObject("Player");
        playerGo.tag = "Player";
        var cc = playerGo.GetComponent<CharacterController>() ?? playerGo.AddComponent<CharacterController>();
        cc.center = new Vector3(0, 0.9f, 0);
        cc.height = 1.8f;
        var pc = playerGo.GetComponent<PlayerController>() ?? playerGo.AddComponent<PlayerController>();
        if (playerGo.GetComponent<WeaponController>() == null) playerGo.AddComponent<WeaponController>();

        Camera cam = Camera.main;
        if (cam != null)
        {
            var tpc = cam.gameObject.AddComponent<ThirdPersonCamera>();
            tpc.target = playerGo.transform;
        }

        var gmGo = new GameObject("GameManager");
        var gm = gmGo.AddComponent<GameManager>();
        gm.player = pc;
        gm.characterPrefabs = charPrefabs.ToArray();
        gm.weaponPrefabs = weaponPrefabs.ToArray();
        gm.crateSystem = gmGo.AddComponent<CrateSystem>();
        gm.worldEvents = gmGo.AddComponent<WorldEventsSystem>();
        gm.shelter = gmGo.AddComponent<ShelterSystem>();
        gm.survivors = gmGo.AddComponent<SurvivorSystem>();
        gm.dayNight = gmGo.AddComponent<DayNightWeatherController>();
        gm.dayNight.directionalSun = UnityEngine.Object.FindObjectOfType<Light>();
        gm.audioManager = gmGo.AddComponent<AudioManager>();
        gm.serverClient = gmGo.AddComponent<GameServerWebSocketClient>();
        gm.shopAndInventory = gmGo.AddComponent<ShopAndInventorySystem>();
        gm.shopAndInventory.ServerClient = gm.serverClient;
        gm.poolManager = gmGo.AddComponent<ObjectPoolManager>();
        gm.questSystem = gmGo.AddComponent<QuestSystem>();
        gm.achievements = gmGo.AddComponent<AchievementsSystem>();
        gm.graphicsQuality = gmGo.AddComponent<GraphicsQualityManager>();

        gm.biomeBuilder = gmGo.AddComponent<BiomeEnvironmentBuilder>();
        gm.biomeBuilder.groundRenderer = ground.GetComponent<Renderer>();
        gm.biomeBuilder.groundMaterials = groundMats.ToArray();
        gm.biomeBuilder.buildingPrefabs = buildingPrefabs.ToArray();
        gm.biomeBuilder.propPrefabs = propPrefabs.ToArray();
        gm.biomeBuilder.treePrefabs = treePrefabs.ToArray();
        gm.biomeBuilder.sunLight = gm.dayNight.directionalSun;

        var surv = gmGo.AddComponent<SurvivalStatsSystem>();
        surv.player = pc;
        surv.shop = gm.shopAndInventory;
        surv.shelter = gm.shelter;
        pc.survivalStats = surv;
        gm.survivalStats = surv;

        var mp = gmGo.AddComponent<MultiplayerManager>();
        mp.serverClient = gm.serverClient;

        var hudCanvasGo = new GameObject("GameplayHudCanvas", typeof(Canvas), typeof(CanvasScaler), typeof(GraphicRaycaster));
        hudCanvasGo.GetComponent<Canvas>().renderMode = RenderMode.ScreenSpaceOverlay;
        var hud = hudCanvasGo.AddComponent<GameHudController>();
        hud.player = pc;
        hud.shop = gm.shopAndInventory;
        hud.worldEvents = gm.worldEvents;
        hud.survival = surv;
        hud.questSystem = gm.questSystem;
        hudCanvasGo.AddComponent<MobileTouchControls>();

        gm.stageSpawner = gmGo.AddComponent<StageSpawner>();
        gm.stageSpawner.playerTarget = playerGo.transform;
        gm.stageSpawner.crateSystem = gm.crateSystem;
        gm.stageSpawner.treasureCratePrefab = cratePrefab;
        gm.stageSpawner.poolManager = gm.poolManager;
        gm.stageSpawner.graphicsQuality = gm.graphicsQuality;
        gm.stageSpawner.zombiePrefabs = zombiePrefabs.ToArray();
        hud.stageSpawner = gm.stageSpawner;

        EditorSceneManager.SaveScene(scene, "Assets/Scenes/Gameplay.unity");
        EditorBuildSettings.scenes = new[]
        {
            new EditorBuildSettingsScene("Assets/Scenes/MainMenu.unity", true),
            new EditorBuildSettingsScene("Assets/Scenes/Gameplay.unity", true)
        };
        AssetDatabase.SaveAssets();
        AssetDatabase.Refresh();
        Debug.Log("Zombie Survival 3D FULL Setup Complete! All 5 Character, 7 Zombie, 8 Weapon, 21 Env Prefabs, 13 PBR Mats, HUD, MainMenu & Gameplay wired.");
    }

    private static AnimatorController BuildStateMachine(string path)
    {
        var existing = AssetDatabase.LoadAssetAtPath<AnimatorController>(path);
        if (existing != null) return existing;
        var ctrl = AnimatorController.CreateAnimatorControllerAtPath(path);
        ctrl.AddParameter("Speed", AnimatorControllerParameterType.Float);
        ctrl.AddParameter("IsAiming", AnimatorControllerParameterType.Bool);
        ctrl.AddParameter("Attack", AnimatorControllerParameterType.Trigger);
        ctrl.AddParameter("IsDead", AnimatorControllerParameterType.Bool);
        var sm = ctrl.layers[0].stateMachine;
        var idle = sm.AddState("Idle");
        var walk = sm.AddState("Walk");
        var run = sm.AddState("Run");
        var atk = sm.AddState("Attack");
        var death = sm.AddState("Death");
        sm.defaultState = idle;
        var t1 = idle.AddTransition(walk); t1.AddCondition(AnimatorConditionMode.Greater, 0.1f, "Speed"); t1.hasExitTime = false;
        var t2 = walk.AddTransition(idle); t2.AddCondition(AnimatorConditionMode.Less, 0.1f, "Speed"); t2.hasExitTime = false;
        var t3 = walk.AddTransition(run); t3.AddCondition(AnimatorConditionMode.Greater, 0.7f, "Speed"); t3.hasExitTime = false;
        var t4 = run.AddTransition(walk); t4.AddCondition(AnimatorConditionMode.Less, 0.7f, "Speed"); t4.hasExitTime = false;
        var t5 = sm.AddAnyStateTransition(atk); t5.AddCondition(AnimatorConditionMode.If, 0f, "Attack");
        var t6 = sm.AddAnyStateTransition(death); t6.AddCondition(AnimatorConditionMode.If, 0f, "IsDead");
        return ctrl;
    }

    private static GameObject CreateModelPrefab(string objPath, string prefabPath, bool isZombie, AnimatorController ctrl)
    {
        var src = AssetDatabase.LoadAssetAtPath<GameObject>(objPath);
        if (src == null) return null;
        var inst = (GameObject)PrefabUtility.InstantiatePrefab(src);
        var rig = inst.AddComponent<ProceduralRigAnimator>();
        rig.isZombie = isZombie;
        var anim = inst.AddComponent<Animator>();
        anim.runtimeAnimatorController = ctrl;
        rig.optionalUnityAnimator = anim;
        if (isZombie) inst.AddComponent<ZombieAI>();
        var prefab = PrefabUtility.SaveAsPrefabAsset(inst, prefabPath);
        UnityEngine.Object.DestroyImmediate(inst);
        return prefab;
    }

    private static GameObject CreateStaticPrefab(string objPath, string prefabPath)
    {
        var src = AssetDatabase.LoadAssetAtPath<GameObject>(objPath);
        if (src == null) return null;
        var inst = (GameObject)PrefabUtility.InstantiatePrefab(src);
        var prefab = PrefabUtility.SaveAsPrefabAsset(inst, prefabPath);
        UnityEngine.Object.DestroyImmediate(inst);
        return prefab;
    }

    private static GameObject CreateCratePrefab(string objPath, string prefabPath)
    {
        var src = AssetDatabase.LoadAssetAtPath<GameObject>(objPath);
        if (src == null) return null;
        var inst = (GameObject)PrefabUtility.InstantiatePrefab(src);
        inst.AddComponent<CrateLidAnimator>();
        var prefab = PrefabUtility.SaveAsPrefabAsset(inst, prefabPath);
        UnityEngine.Object.DestroyImmediate(inst);
        return prefab;
    }

    private static void PlaceEnvModel(string objPath, Vector3 pos, float yaw, bool markStatic)
    {
        var src = AssetDatabase.LoadAssetAtPath<GameObject>(objPath);
        if (src == null) return;
        var inst = (GameObject)PrefabUtility.InstantiatePrefab(src);
        inst.transform.position = pos;
        inst.transform.rotation = Quaternion.Euler(0f, yaw, 0f);
        if (markStatic)
        {
            GameObjectUtility.SetStaticEditorFlags(inst,
                StaticEditorFlags.OccluderStatic | StaticEditorFlags.OccludeeStatic |
                StaticEditorFlags.NavigationStatic | StaticEditorFlags.BatchingStatic);
            var renderers = inst.GetComponentsInChildren<Renderer>();
            if (renderers.Length > 0)
            {
                var lod = inst.AddComponent<LODGroup>();
                lod.SetLODs(new[] { new LOD(0.08f, renderers) });
                lod.RecalculateBounds();
            }
        }
    }
}
