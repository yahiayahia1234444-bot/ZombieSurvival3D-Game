using System;
using System.Collections.Concurrent;
using System.Net.WebSockets;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>
    /// Thread-safe silent WebSocket client matching the live Node.js server protocol (/server/index.js).
    /// Auto-reconnects with exponential backoff and dispatches all callbacks onto Unity's main thread.
    /// </summary>
    public class GameServerWebSocketClient : MonoBehaviour
    {
        [SerializeField] private string serverUrl = "wss://zombie-survival-3d-server.onrender.com";
        [SerializeField] private bool autoConnectOnStart = true;
        [SerializeField] private bool autoReconnect = true;
        [SerializeField] private float maxReconnectDelaySeconds = 30f;

        private ClientWebSocket _ws;
        private CancellationTokenSource _cts;
        private readonly ConcurrentQueue<string> _incomingQueue = new ConcurrentQueue<string>();
        private readonly ConcurrentQueue<bool> _connectionEvents = new ConcurrentQueue<bool>();
        private float _heartbeatTimer;
        private float _reconnectTimer;
        private float _reconnectDelay = 2f;
        private bool _wasConnected;
        private bool _connecting;
        private bool _shuttingDown;

        public bool IsConnected => _ws != null && _ws.State == WebSocketState.Open;
        public event Action<string> OnJsonMessage;
        public event Action<bool> OnConnectionChanged;

        private async void Start()
        {
            if (autoConnectOnStart) await ConnectAutoAsync();
        }

        private void Update()
        {
            while (_connectionEvents.TryDequeue(out bool state))
            {
                OnConnectionChanged?.Invoke(state);
            }
            while (_incomingQueue.TryDequeue(out string msg))
            {
                OnJsonMessage?.Invoke(msg);
            }

            if (IsConnected)
            {
                _heartbeatTimer += Time.unscaledDeltaTime;
                if (_heartbeatTimer >= 25f)
                {
                    _heartbeatTimer = 0f;
                    _ = SendJsonAsync("{\"type\":\"ping\"}");
                }
            }
            else if (autoReconnect && !_connecting && !_shuttingDown && _wasConnected)
            {
                _reconnectTimer += Time.unscaledDeltaTime;
                if (_reconnectTimer >= _reconnectDelay)
                {
                    _reconnectTimer = 0f;
                    _reconnectDelay = Mathf.Min(maxReconnectDelaySeconds, _reconnectDelay * 1.8f);
                    _ = ConnectAutoAsync();
                }
            }
        }

        public async Task ConnectAutoAsync()
        {
            if (_connecting || _shuttingDown) return;
            _connecting = true;
            try
            {
                _cts?.Cancel();
                _cts?.Dispose();
                _cts = new CancellationTokenSource();
                _ws?.Dispose();
                _ws = new ClientWebSocket();
                await _ws.ConnectAsync(new Uri(serverUrl), _cts.Token);
                _wasConnected = true;
                _reconnectDelay = 2f;
                _reconnectTimer = 0f;
                _connectionEvents.Enqueue(true);
                _ = ReceiveLoopAsync(_cts.Token);
            }
            catch (Exception ex)
            {
                _connectionEvents.Enqueue(false);
                CrashDiagnostics.RecordError("WS_CONNECT", ex);
            }
            finally
            {
                _connecting = false;
            }
        }

        public async Task SendJsonAsync(string json)
        {
            if (!IsConnected) return;
            try
            {
                var bytes = Encoding.UTF8.GetBytes(json);
                await _ws.SendAsync(new ArraySegment<byte>(bytes), WebSocketMessageType.Text, true, CancellationToken.None);
            }
            catch (Exception ex)
            {
                CrashDiagnostics.RecordError("WS_SEND", ex);
            }
        }

        public static string Escape(string s) =>
            (s ?? string.Empty).Replace("\\", "\\\\").Replace("\"", "\\\"").Replace("\n", "\\n").Replace("\r", "\\r");

        public Task AuthenticateAsync(string userId, string displayName) =>
            SendJsonAsync($"{{\"type\":\"auth\",\"userId\":\"{Escape(userId)}\",\"displayName\":\"{Escape(displayName)}\"}}");

        public Task RequestRestoreInventoryAsync(string playerId) =>
            SendJsonAsync($"{{\"type\":\"restore_inventory\",\"playerId\":\"{Escape(playerId)}\"}}");

        public Task BuyWeaponAsync(string weaponId, string txId) =>
            SendJsonAsync($"{{\"type\":\"buy_weapon\",\"weaponId\":\"{Escape(weaponId)}\",\"txId\":\"{Escape(txId)}\"}}");

        public Task ReportStageClearAsync(int stageNumber, string txId) =>
            SendJsonAsync($"{{\"type\":\"stage_clear\",\"stage\":{stageNumber},\"txId\":\"{Escape(txId)}\"}}");

        public Task SyncProfileAsync(string playerId, long cash, long gems, int highestStage) =>
            SendJsonAsync($"{{\"type\":\"sync_profile\",\"playerId\":\"{Escape(playerId)}\",\"cash\":{cash},\"gems\":{gems},\"highestStage\":{highestStage}}}");

        public Task CreateRoomAsync(string mode, int stage) =>
            SendJsonAsync($"{{\"type\":\"create_room\",\"mode\":\"{Escape(mode)}\",\"stage\":{stage}}}");

        public Task SendFriendRequestAsync(string targetPlayerId) =>
            SendJsonAsync($"{{\"type\":\"friend_request\",\"targetPlayerId\":\"{Escape(targetPlayerId)}\"}}");

        public Task SendPlayerStateAsync(float x, float y, float z, float yaw, float hp) =>
            SendJsonAsync($"{{\"type\":\"player_state\",\"x\":{x:0.00},\"y\":{y:0.00},\"z\":{z:0.00},\"yaw\":{yaw:0.0},\"hp\":{hp:0.0}}}");

        private async Task ReceiveLoopAsync(CancellationToken ct)
        {
            var buf = new byte[16384];
            var sb = new StringBuilder();
            try
            {
                while (_ws != null && _ws.State == WebSocketState.Open && !ct.IsCancellationRequested)
                {
                    sb.Clear();
                    WebSocketReceiveResult res;
                    do
                    {
                        res = await _ws.ReceiveAsync(new ArraySegment<byte>(buf), ct);
                        if (res.MessageType == WebSocketMessageType.Close) return;
                        sb.Append(Encoding.UTF8.GetString(buf, 0, res.Count));
                    } while (!res.EndOfMessage);
                    _incomingQueue.Enqueue(sb.ToString());
                }
            }
            catch (Exception ex)
            {
                CrashDiagnostics.RecordError("WS_RECV", ex);
            }
            finally
            {
                _connectionEvents.Enqueue(false);
            }
        }

        private void OnDestroy()
        {
            _shuttingDown = true;
            _cts?.Cancel();
            _cts?.Dispose();
            _ws?.Dispose();
        }
    }
}
