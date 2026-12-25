using UnityEngine;
using UnityEngine.EventSystems;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>
    /// Full Android mobile touch input bridge: virtual joystick, look drag delta,
    /// Fire, Aim/ADS, Reload, Jump, Crouch, Sprint, Swap Weapon, Grenade, Medkit, Crate Interact.
    /// Automatically merges with PC keyboard/mouse input during Unity Editor preview.
    /// </summary>
    public static class MobileInputState
    {
        public static Vector2 MoveAxis;
        public static Vector2 LookDelta;
        public static bool Firing;
        public static bool Aiming;
        public static bool Sprinting;
        public static bool JumpQueued;
        public static bool CrouchToggleQueued;
        public static bool ReloadQueued;
        public static bool InteractQueued;
        public static bool MedkitQueued;
        public static bool GrenadeQueued;
        public static bool SwapWeaponQueued;

        public static Vector2 ConsumeLookDelta()
        {
            var d = LookDelta;
            LookDelta = Vector2.zero;
            return d;
        }
    }

    public class MobileTouchControls : MonoBehaviour
    {
        public bool forceShowInEditor = true;

        private void Awake()
        {
            gameObject.SetActive(Application.isMobilePlatform || forceShowInEditor);
        }

        public void OnFireDown() => MobileInputState.Firing = true;
        public void OnFireUp() => MobileInputState.Firing = false;
        public void OnAimToggle() => MobileInputState.Aiming = !MobileInputState.Aiming;
        public void OnSprintToggle() => MobileInputState.Sprinting = !MobileInputState.Sprinting;
        public void OnJump() => MobileInputState.JumpQueued = true;
        public void OnCrouch() => MobileInputState.CrouchToggleQueued = true;
        public void OnReload() => MobileInputState.ReloadQueued = true;
        public void OnInteract() => MobileInputState.InteractQueued = true;
        public void OnMedkit() => MobileInputState.MedkitQueued = true;
        public void OnGrenade() => MobileInputState.GrenadeQueued = true;
        public void OnSwapWeapon() => MobileInputState.SwapWeaponQueued = true;
    }

    public class VirtualJoystickPad : MonoBehaviour, IPointerDownHandler, IDragHandler, IPointerUpHandler
    {
        public float maxRadius = 64f;
        public RectTransform handle;
        private Vector2 _origin;

        public void OnPointerDown(PointerEventData e)
        {
            _origin = e.position;
            OnDrag(e);
        }

        public void OnDrag(PointerEventData e)
        {
            Vector2 delta = Vector2.ClampMagnitude(e.position - _origin, maxRadius);
            MobileInputState.MoveAxis = delta / Mathf.Max(1f, maxRadius);
            if (handle != null) handle.anchoredPosition = delta;
        }

        public void OnPointerUp(PointerEventData e)
        {
            MobileInputState.MoveAxis = Vector2.zero;
            if (handle != null) handle.anchoredPosition = Vector2.zero;
        }
    }

    public class TouchLookPad : MonoBehaviour, IDragHandler
    {
        public float touchSensitivity = 0.25f;
        public void OnDrag(PointerEventData e) => MobileInputState.LookDelta += e.delta * touchSensitivity;
    }
}
