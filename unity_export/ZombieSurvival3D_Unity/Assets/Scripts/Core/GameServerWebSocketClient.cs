using System;
using System.Net.WebSockets;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using UnityEngine;

namespace ZombieSurvival3D.Core
{
    /// <summary>
    /// Connects silently to the existing Zombie Survival 3D Node.js WebSocket server.
    /// Uses the exact same JSON actions as the Android client:
    /// auth, restore_inventory, sync_inventory, buy_weapon, equip_weapon, friend requests, squad & PvP.
    /// </summary>
    public class GameServerWebSocketClient : MonoBehaviour
    {
        // Kept hidden from player UI.
        [SerializeField] private string serverUrl = "wss://zombie-survival-3d-server.onrender.com";
        private ClientWebSocket _ws;
        private CancellationTokenSource _cts;

        public bool IsConnected => _ws != null && _ws.State == WebSocketState.Open;
        public event Action<string> OnJsonMessage;

        public async void Start()
        {
            await ConnectAutoAsync();
        }

        public async Task ConnectAutoAsync()
        {
            try
            {
                _cts?.Cancel();
                _cts = new CancellationTokenSource();
                _ws = new ClientWebSocket();
                await _ws.ConnectAsync(new Uri(serverUrl), _cts.Token);
                _ = ReceiveLoopAsync(_cts.Token);
            }
            catch (Exception ex)
            {
                CrashDiagnostics.RecordError("WS_CONNECT", ex);
            }
        }

        public async Task SendJsonAsync(string json)
        {
            if (!IsConnected) return;
            var bytes = Encoding.UTF8.GetBytes(json);
            await _ws.SendAsync(new ArraySegment<byte>(bytes), WebSocketMessageType.Text, true, CancellationToken.None);
        }

        public Task RequestRestoreInventoryAsync(string playerId) =>
            SendJsonAsync($"{{"type":"restore_inventory","playerId":"{playerId}"}}");

        public Task BuyWeaponAsync(string weaponId, string txId) =>
            SendJsonAsync($"{{"type":"buy_weapon","weaponId":"{weaponId}","txId":"{txId}"}}");

        private async Task ReceiveLoopAsync(CancellationToken ct)
        {
            var buf = new byte[8192];
            while (_ws != null && _ws.State == WebSocketState.Open && !ct.IsCancellationRequested)
            {
                var res = await _ws.ReceiveAsync(new ArraySegment<byte>(buf), ct);
                if (res.MessageType == WebSocketMessageType.Close) break;
                var msg = Encoding.UTF8.GetString(buf, 0, res.Count);
                OnJsonMessage?.Invoke(msg);
            }
        }

        private void OnDestroy()
        {
            _cts?.Cancel();
            _ws?.Dispose();
        }
    }
}
