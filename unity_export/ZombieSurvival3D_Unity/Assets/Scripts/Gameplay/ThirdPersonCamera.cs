using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    public class ThirdPersonCamera : MonoBehaviour
    {
        public Transform target;
        public float distanceHip = 4.6f;
        public float distanceAds = 2.6f;
        public float shoulderOffset = 0.65f;
        public float heightOffset = 1.65f;
        public float sensitivity = 2.2f;

        private float _yaw;
        private float _pitch = 10f;
        private Camera _cam;

        private void Awake() => _cam = GetComponent<Camera>();

        private void LateUpdate()
        {
            if (target == null) return;
            Vector2 touchLook = MobileInputState.ConsumeLookDelta();
            _yaw += Input.GetAxis("Mouse X") * sensitivity + touchLook.x;
            _pitch = Mathf.Clamp(_pitch - Input.GetAxis("Mouse Y") * sensitivity - touchLook.y, -28f, 45f);
            target.rotation = Quaternion.Euler(0f, _yaw, 0f);

            var player = target.GetComponent<PlayerController>();
            bool aiming = player != null && player.isAiming;
            float dist = aiming ? distanceAds : distanceHip;
            if (_cam != null) _cam.fieldOfView = Mathf.Lerp(_cam.fieldOfView, aiming ? 42f : 62f, Time.deltaTime * 10f);

            Quaternion rot = Quaternion.Euler(_pitch, _yaw, 0f);
            Vector3 pivot = target.position + Vector3.up * heightOffset + target.right * shoulderOffset;
            Vector3 desired = pivot + rot * (Vector3.back * dist);
            transform.position = Vector3.Lerp(transform.position, desired, Time.deltaTime * 16f);
            transform.LookAt(pivot + rot * (Vector3.forward * 20f));
        }
    }
}
