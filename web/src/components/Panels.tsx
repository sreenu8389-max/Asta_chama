import React, { useState } from 'react';
import {
  activeConfig,
  clearCustomFirebaseConfig,
  DEFAULT_DATABASE_ID,
  saveCustomFirebaseConfig,
  type FirebaseWebConfig
} from '../firebase';
import {
  PLAYER_COLORS,
  type PlayerId
} from '../game/hardEngine';
import type { AnnouncementDoc, FriendDoc, OnlineProfile } from '../onlineService';

export interface LocalProfileStats {
  displayName: string;
  gamesPlayed: number;
  gamesWon: number;
  totalCaptures: number;
}

export function FirebaseConfigCard({ configured }: { configured: boolean }) {
  const [open, setOpen] = useState(!configured);
  const [apiKey, setApiKey] = useState(activeConfig?.apiKey || '');
  const [authDomain, setAuthDomain] = useState(activeConfig?.authDomain || '');
  const [projectId, setProjectId] = useState(activeConfig?.projectId || '');
  const [storageBucket, setStorageBucket] = useState(activeConfig?.storageBucket || '');
  const [messagingSenderId, setMessagingSenderId] = useState(activeConfig?.messagingSenderId || '');
  const [appId, setAppId] = useState(activeConfig?.appId || '');
  const [databaseId, setDatabaseId] = useState(activeConfig?.databaseId || DEFAULT_DATABASE_ID);
  const [formErr, setFormErr] = useState<string | null>(null);

  const hasStoredCustom = (() => {
    try {
      return Boolean(localStorage.getItem('asta_chamma_firebase_web_config'));
    } catch {
      return false;
    }
  })();

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    if (!apiKey.trim() || !projectId.trim() || !appId.trim()) {
      setFormErr('Please enter API Key, Project ID, and App ID from your Firebase Web App settings.');
      return;
    }
    setFormErr(null);
    const cfg: FirebaseWebConfig = {
      apiKey: apiKey.trim(),
      authDomain: authDomain.trim() || `${projectId.trim()}.firebaseapp.com`,
      projectId: projectId.trim(),
      storageBucket: storageBucket.trim() || `${projectId.trim()}.firebasestorage.app`,
      messagingSenderId: messagingSenderId.trim(),
      appId: appId.trim(),
      databaseId: databaseId.trim() || DEFAULT_DATABASE_ID
    };
    saveCustomFirebaseConfig(cfg);
  };

  return (
    <div className="card">
      <div className="card-header-row">
        <h2>{configured ? 'Firebase Online Backend Connected' : 'Connect Firebase for Online Play'}</h2>
        <button type="button" className="chip" onClick={() => setOpen((v) => !v)}>
          {open ? 'Hide Config' : 'Edit Config'}
        </button>
      </div>
      <p className="muted-sm">
        {configured
          ? `Connected to project "${activeConfig?.projectId || ''}" (database: ${activeConfig?.databaseId || DEFAULT_DATABASE_ID}).`
          : 'Online rooms, Google Sign-In, single-device login sync, friends, and global leaderboard use your Firebase Web App config. You can bake VITE_FIREBASE_* secrets in GitHub Actions, upload firebase-config.json beside index.html, or paste it here (saved locally in this browser).'}
      </p>
      {open && (
        <form className="config-form" onSubmit={handleSave}>
          <div className="form-grid">
            <label>
              <span>API Key *</span>
              <input value={apiKey} onChange={(e) => setApiKey(e.target.value)} placeholder="AIza..." />
            </label>
            <label>
              <span>Project ID *</span>
              <input value={projectId} onChange={(e) => setProjectId(e.target.value)} placeholder="my-firebase-project" />
            </label>
            <label>
              <span>App ID *</span>
              <input value={appId} onChange={(e) => setAppId(e.target.value)} placeholder="1:123456:web:abc..." />
            </label>
            <label>
              <span>Auth Domain</span>
              <input value={authDomain} onChange={(e) => setAuthDomain(e.target.value)} placeholder="project.firebaseapp.com" />
            </label>
            <label>
              <span>Storage Bucket</span>
              <input value={storageBucket} onChange={(e) => setStorageBucket(e.target.value)} placeholder="project.firebasestorage.app" />
            </label>
            <label>
              <span>Messaging Sender ID</span>
              <input value={messagingSenderId} onChange={(e) => setMessagingSenderId(e.target.value)} placeholder="1234567890" />
            </label>
          </div>
          <label className="full-field">
            <span>Firestore Database ID</span>
            <input value={databaseId} onChange={(e) => setDatabaseId(e.target.value)} />
          </label>
          {formErr && <p className="inline-error">{formErr}</p>}
          <div className="row">
            <button type="submit" className="btn btn-gold">
              Save &amp; Connect Firebase
            </button>
            {hasStoredCustom && (
              <button type="button" className="btn btn-outline" onClick={clearCustomFirebaseConfig}>
                Clear Saved Config
              </button>
            )}
          </div>
        </form>
      )}
    </div>
  );
}

export function LeaderboardCard({ rows, configured }: { rows: OnlineProfile[]; configured: boolean }) {
  return (
    <div className="card">
      <h2>Global Leaderboard</h2>
      {!configured ? (
        <p className="muted-sm">Connect Firebase to load live player rankings across Android, Web, and Windows PC.</p>
      ) : rows.length === 0 ? (
        <p className="muted-sm">No public leaderboard entries yet. Finish an online match to claim #1!</p>
      ) : (
        <ul className="score-list">
          {rows.map((p, idx) => (
            <li key={p.userId}>
              <span className="rank-badge">#{idx + 1}</span>
              <span className={`presence-dot ${p.onlineStatus === 'ONLINE' ? 'p-online' : p.onlineStatus === 'IN_GAME' ? 'p-busy' : 'p-off'}`} />
              <span>{p.displayName}</span>
              <span className="score-meta">
                {p.gamesWon || 0}W · {p.gamesPlayed || 0}G
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function FriendsAndAnnouncements({
  friends,
  announcements,
  signedIn
}: {
  friends: FriendDoc[];
  announcements: AnnouncementDoc[];
  signedIn: boolean;
}) {
  return (
    <div className="two-col-cards">
      <div className="card">
        <h2>Friends</h2>
        {!signedIn ? (
          <p className="muted-sm">Sign in with Google to sync your cross-platform friends list.</p>
        ) : friends.length === 0 ? (
          <p className="muted-sm">No friends added yet. Add friends from the Android app and they appear here automatically.</p>
        ) : (
          <ul className="score-list">
            {friends.map((f) => (
              <li key={f.friendUid}>
                <span className="avatar-sm">{(f.displayName || 'F').slice(0, 1).toUpperCase()}</span>
                <span>{f.displayName || 'Friend'}</span>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="card">
        <h2>Announcements</h2>
        {announcements.length === 0 ? (
          <div className="announcement-item">
            <strong>New Year &amp; Launch Offer: 1 Month Free PRO</strong>
            <p className="muted-sm">
              Everyone enjoys full PRO access — including Gold &amp; Silver 9×9 Pedda Asta Chamma boards — free through January 31, 2027. No card required and no auto-renewal.
            </p>
          </div>
        ) : (
          announcements.map((a) => (
            <div key={a.id} className="announcement-item">
              <strong>{a.title}</strong>
              <p className="muted-sm">{a.body}</p>
            </div>
          ))
        )}
      </div>
    </div>
  );
}

export function RulesAndSetupTab({
  playerNames,
  team1Name,
  team2Name,
  onChangePlayerName,
  onChangeTeamName,
  onResetNames
}: {
  playerNames: Record<PlayerId, string>;
  team1Name: string;
  team2Name: string;
  onChangePlayerName: (id: PlayerId, name: string) => void;
  onChangeTeamName: (team: 1 | 2, name: string) => void;
  onResetNames: () => void;
}) {
  return (
    <div className="stack-gap">
      <div className="card">
        <div className="card-header-row">
          <h2>Custom Player &amp; Team Names</h2>
          <button type="button" className="chip" onClick={onResetNames}>
            Reset Defaults
          </button>
        </div>
        <div className="form-grid">
          {(['ONE', 'TWO', 'THREE', 'FOUR'] as PlayerId[]).map((id, i) => (
            <label key={id}>
              <span className="label-inline">
                <i className="dot" style={{ backgroundColor: PLAYER_COLORS[id] }} />
                Player {i + 1} Name
              </span>
              <input
                maxLength={24}
                value={playerNames[id]}
                onChange={(e) => onChangePlayerName(id, e.target.value)}
              />
            </label>
          ))}
          <label>
            <span>Team 1 (2×2: P1 + P2)</span>
            <input maxLength={24} value={team1Name} onChange={(e) => onChangeTeamName(1, e.target.value)} />
          </label>
          <label>
            <span>Team 2 (2×2: P3 + P4)</span>
            <input maxLength={24} value={team2Name} onChange={(e) => onChangeTeamName(2, e.target.value)} />
          </label>
        </div>
      </div>

      <div className="two-col-cards">
        <div className="card">
          <h2>Easy &amp; Medium (5×5 Classic)</h2>
          <ul className="rules-list">
            <li>4 cowrie shells or 4 tamarind seeds (all down = <strong>8</strong>).</li>
            <li>4 pawns per player starting directly in Home — no entry score needed.</li>
            <li>Bonus roll on <strong>4</strong> or <strong>8</strong>, and on capturing an opponent.</li>
            <li>At least <strong>1 capture</strong> is required before entering the inner ring; otherwise pawns loop the outer circle.</li>
            <li><strong>Easy</strong> marks the 4 outer home houses + center as safe. <strong>Medium</strong> carved wood board adds the 4 diagonal corner inner safe houses too.</li>
            <li>First player (or team in 2×2) to bring all pawns into the center goal wins.</li>
          </ul>
        </div>

        <div className="card">
          <h2>Hard (9×9 Pedda Asta Chamma)</h2>
          <ul className="rules-list">
            <li>8 shells or seeds &amp; 8 pawns per player on embossed Gold / Silver boards.</li>
            <li><strong>All down = 16.</strong> Bonus rolls on <strong>4, 6, 8, 11, 16</strong> (and captures).</li>
            <li><strong>1 up</strong> can be played as <strong>1</strong> or <strong>11 (+bonus)</strong>. (2 is strictly 2.)</li>
            <li>Direct in-house start. At least 1 kill unlocks Ring 1 (otherwise pawns loop Ring 0).</li>
            <li>Ring 0 → Ring 1 jumps diagonally directly to the next safe house on the left.</li>
            <li><strong>Zuvva Rule:</strong> Form a <strong>Big Juvva (×4)</strong> at the Zuvva point first, then a <strong>Chinna Juvva (×2)</strong>. Remaining 2 coins move solo.</li>
            <li>Single or small cannot pass or share a non-safe cell with Big Juvva; single cannot pass or sit with Small Juvva.</li>
            <li>Only Big Juvva can kill Big Juvva. Single cannot kill Small or Big. Big Juvva can kill Small or Single.</li>
            <li>Big Juvva moves 1 step per 4 on <strong>4, 8, 12, 16</strong>. Small Juvva moves 1 step per 2 on <strong>2, 4, 6, 8, 12, 16</strong>.</li>
            <li><strong>Score 7 cannot kill</strong> — even on a bonus turn, rolling 7 cancels the kill &amp; bonus (you can still move safely).</li>
          </ul>
        </div>
      </div>
    </div>
  );
}
