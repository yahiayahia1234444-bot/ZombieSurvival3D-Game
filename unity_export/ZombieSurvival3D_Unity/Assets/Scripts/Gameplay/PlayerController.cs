using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    [RequireComponent(typeof(CharacterController))]
    public class PlayerController : MonoBehaviour
    {
        public float moveSpeed = 6.2f;
        public float sprintMultiplier = 1.42f;
        public float crouchMultiplier = 0.55f;
        public float sensitivity = 1.0f;
        public bool isCrouching;
        public bool isAiming;

        private CharacterController _cc;
        private Vector3 _velocity;

        private void Awake() => _cc = GetComponent<CharacterController>();

        private void Update()
        {
            float h = Input.GetAxis("Horizontal");
            float v = Input.GetAxis("Vertical");
            float mult = isCrouching ? crouchMultiplier : (Input.GetKey(KeyCode.LeftShift) ? sprintMultiplier : 1f);
            Vector3 dir = (transform.right * h + transform.forward * v).normalized;
            _cc.Move(dir * (moveSpeed * mult * Time.deltaTime));
            if (_cc.isGrounded && _velocity.y < 0f) _velocity.y = -2f;
            _velocity.y += Physics.gravity.y * Time.deltaTime;
            _cc.Move(_velocity * Time.deltaTime);
        }
    }
}
