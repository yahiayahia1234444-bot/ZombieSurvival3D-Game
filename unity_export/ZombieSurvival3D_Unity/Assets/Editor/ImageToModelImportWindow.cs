using System.IO;
using UnityEditor;
using UnityEngine;

public class ImageToModelImportWindow : EditorWindow
{
    [MenuItem("Window/Zombie Survival/Import 3D Model or Reference Image")]
    public static void ShowWindow() => GetWindow<ImageToModelImportWindow>("Asset Importer");

    private void OnGUI()
    {
        GUILayout.Label("3D Model & 2D Reference Image Importer", EditorStyles.boldLabel);
        EditorGUILayout.HelpBox(
            "IMPORTANT: A flat 2D image CANNOT become a real rigged 3D mesh automatically inside Unity. " +
            "Import real .FBX, .OBJ, .GLB, or .GLTF models generated in Blender, Tripo3D, or Meshy into Assets/Models/.",
            MessageType.Info);

        if (GUILayout.Button("Import 3D Model (.fbx / .obj / .glb / .gltf)"))
        {
            string src = EditorUtility.OpenFilePanel("Select 3D Model", "", "fbx,obj,glb,gltf");
            if (!string.IsNullOrEmpty(src))
            {
                string dest = Path.Combine("Assets/Models", Path.GetFileName(src));
                File.Copy(src, dest, true);
                AssetDatabase.Refresh();
                Debug.Log("Imported 3D model to " + dest);
            }
        }

        if (GUILayout.Button("Import 2D Reference / Portrait Image (.png / .jpg)"))
        {
            string src = EditorUtility.OpenFilePanel("Select Reference Image", "", "png,jpg,jpeg");
            if (!string.IsNullOrEmpty(src))
            {
                string dest = Path.Combine("Assets/Textures", Path.GetFileName(src));
                File.Copy(src, dest, true);
                AssetDatabase.Refresh();
                Debug.Log("Imported 2D reference texture to " + dest);
            }
        }
    }
}
