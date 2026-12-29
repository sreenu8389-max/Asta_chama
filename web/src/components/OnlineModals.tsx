import React from 'react';
import { PLAYER_COLORS, type PlayerId } from '../game/hardEngine';

export function VictoryModal({
  winnerId,
  winnerName,
  isOnline,
  onPlayAgain,
  onBackToLobby,
  onClose
}: {
  winnerId: PlayerId;
  winnerName: string;
  isOnline: boolean;
  onPlayAgain: () => void;
  onBackToLobby: () => void;
  onClose: () => void;
}) {
  return (
    <div className="modal-backdrop">
      <div className="modal modal-center">
        <div className="victory-trophy" aria-hidden="true">🏆</div>
        <h3>{winnerName} Wins!</h3>
        <p className="muted-sm">
          <span
            className="dot"
            style={{
              display: 'inline-block',
              marginRight: 6,
              verticalAlign: 'middle',
              backgroundColor: PLAYER_COLORS[winnerId]
            }}
          />
          All coins reached the center goal safely. Great match!
        </p>
        <div className="row modal-actions">
          <button type="button" className="btn btn-gold" onClick={onPlayAgain}>
            {isOnline ? 'New Local Match' : 'Play Again'}
          </button>
          {isOnline && (
            <button type="button" className="btn btn-outline" onClick={onBackToLobby}>
              Back to Lobby
            </button>
          )}
          <button type="button" className="btn btn-outline" onClick={onClose}>
            View Board
          </button>
        </div>
      </div>
    </div>
  );
}

export function LeaveRoomModal({
  inviteCode,
  onConfirm,
  onCancel
}: {
  inviteCode: string;
  onConfirm: () => void;
  onCancel: () => void;
}) {
  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h3>Leave Room {inviteCode}?</h3>
        <p className="muted-sm">
          You can return to active matches later from the Online Lobby, or switch to a local match anytime.
        </p>
        <div className="row modal-actions">
          <button type="button" className="btn btn-outline" onClick={onCancel}>
            Stay in Match
          </button>
          <button type="button" className="btn btn-gold" onClick={onConfirm}>
            Leave Room
          </button>
        </div>
      </div>
    </div>
  );
}

export function TakeoverModal({
  deviceName,
  platform,
  onCancel,
  onConfirm
}: {
  deviceName: string;
  platform: string;
  onCancel: () => void;
  onConfirm: () => void;
}) {
  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h3>Log Out Other Device?</h3>
        <p>
          Your account is currently signed in on <strong>{deviceName}</strong> ({platform}).
          Only 1 active login is allowed at a time. Continue here to log out the other device?
        </p>
        <div className="row modal-actions">
          <button type="button" className="btn btn-outline" onClick={onCancel}>
            Cancel &amp; Sign Out
          </button>
          <button type="button" className="btn btn-gold" onClick={onConfirm}>
            Log Out Other Device
          </button>
        </div>
      </div>
    </div>
  );
}

export function ForcedLogoutModal({
  message,
  onDismiss
}: {
  message: string;
  onDismiss: () => void;
}) {
  return (
    <div className="modal-backdrop">
      <div className="modal">
        <h3>Signed Out</h3>
        <p>{message}</p>
        <button type="button" className="btn btn-gold" onClick={onDismiss}>
          OK
        </button>
      </div>
    </div>
  );
}
