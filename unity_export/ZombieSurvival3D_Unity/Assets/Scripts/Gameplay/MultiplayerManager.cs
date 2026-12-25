using System.Collections.Generic;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class MultiplayerManager : MonoBehaviour
    {
        public GameServerWebSocketClient serverClient;
        public GameMode activeMode = GameMode.SoloOffline;
        public List<string> squadMemberIds = new List<string>();
        public List<string> friendIds = new List<string>();

        public void StartCoopSquadRoom(int stage)
        {
            activeMode = GameMode.CoopSquad;
            if (serverClient != null && serverClient.IsConnected)
                _ = serverClient.CreateRoomAsync("COOP", stage);
        }

        public void StartPvpMatch(GameMode mode, int stage)
        {
            activeMode = mode;
            if (serverClient != null && serverClient.IsConnected)
                _ = serverClient.CreateRoomAsync(mode.ToString().ToUpperInvariant(), stage);
        }

        public void SendFriendInvite(string playerId)
        {
            if (serverClient != null && serverClient.IsConnected)
                _ = serverClient.SendFriendRequestAsync(playerId);
        }
    }
}
