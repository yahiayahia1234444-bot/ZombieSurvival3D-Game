using UnityEditor;
using UnityEditor.Build.Reporting;
using UnityEngine;

public static class AndroidBuildPipeline
{
    public const string OutputApkPath = "Builds/ZombieSurvival3D.apk";

    [MenuItem("Window/Zombie Survival/1-Click Setup & Build Android APK")]
    public static void SetupAndBuildAndroidApk()
    {
        ProjectSetupWizard.RunFullSetup();
        BuildAndroidApk();
    }

    [MenuItem("Window/Zombie Survival/Build Android APK (ARM64 IL2CPP)")]
    public static void BuildAndroidApk()
    {
        PlayerSettings.companyName = "ZombieSurvivalStudio";
        PlayerSettings.productName = "Zombie Survival 3D";
        PlayerSettings.SetApplicationIdentifier(BuildTargetGroup.Android, "com.aistudio.zombiesurvival3d.kqzmpw");
        PlayerSettings.Android.minSdkVersion = AndroidSdkVersions.AndroidApiLevel24;
        PlayerSettings.Android.targetSdkVersion = AndroidSdkVersions.AndroidApiLevel34;
        PlayerSettings.SetScriptingBackend(BuildTargetGroup.Android, ScriptingImplementation.IL2CPP);
        PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
        PlayerSettings.defaultInterfaceOrientation = UIOrientation.LandscapeLeft;

        System.IO.Directory.CreateDirectory("Builds");
        string[] scenes = { "Assets/Scenes/MainMenu.unity", "Assets/Scenes/Gameplay.unity" };
        var opts = new BuildPlayerOptions
        {
            scenes = scenes,
            locationPathName = OutputApkPath,
            target = BuildTarget.Android,
            options = BuildOptions.None
        };
        BuildReport report = BuildPipeline.BuildPlayer(opts);
        if (report.summary.result == BuildResult.Succeeded)
            Debug.Log("APK BUILD SUCCEEDED: " + opts.locationPathName);
        else
            throw new System.Exception("APK BUILD FAILED: " + report.summary.result);
    }
}
