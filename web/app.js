// Abwar, version web : mêmes écrans que l'appli Android, moteur Kotlin compilé en JavaScript (engine.js).
// Le moteur se charge en arrière-plan : l'accueil s'affiche sans l'attendre.

const DOUBLE_TAP_MS = 300;
const KEPT_GAMES = 2;
const MAX_LENGTH = 280;
const MAX_PLAYERS_PER_CARD = 3;
const DURATION_MIN = 1;
const DURATION_MAX = 20;
const DEFAULT_DURATION = 5;
const PREVIEW_SIPS = 3;
const PLAYER_TAG = '%plr%';
const SIPS_TAG = '%gog%';
const TAGS = /%plr%|%gog%/g;
const CARD_BACKGROUNDS = ['#B5524F', '#00845A', '#4A787E', '#022B3A'];
const THEME = { setup: '#00845A', cards: '#00845A', difficulty: '#022B3A', end: '#022B3A' };

const K = {
  screen: 'abwar.screen',
  names: 'abwar.names',
  players: 'abwar.players',
  length: 'abwar.length',
  custom: 'abwar.custom',
  game: 'abwar.game',
  results: 'abwar.results',
  recent: 'abwar.recent',
};

/** Textes de res/values/strings.xml. Pluriels : en français, 0 et 1 prennent le singulier. */
const one = (n) => n < 2;
const T = {
  playersTitle: (n) => `Maisonneux (${n})`,
  playerHint: (i) => `Maisonneux n°${i}`,
  removePlayer: (name) => `Retirer ${name}`,
  myCards: (n) => `Mes cartes (${n})`,
  cardsTitle: (n) => `MES CARTES (${n})`,
  ready: 'Est-ce que tout le monde est prêt ?',
  ruleEnded: (t) => `Fin de la règle : ${t}`,
  addSip: (p) => `Une gorgée de plus pour ${p}`,
  removeSip: (p) => `Une gorgée de moins pour ${p}`,
  addCardSips: (n, p) => (one(n) ? `Ajouter ${n} gorgée à ${p}` : `Ajouter ${n} gorgées à ${p}`),
  undoCardSips: (n, p) => (one(n) ? `Annuler la gorgée ajoutée à ${p}` : `Annuler les ${n} gorgées ajoutées à ${p}`),
  leavePlayer: (p) => `Faire partir ${p}`,
  rulesBadge: (n) => (one(n) ? `${n} règle en cours` : `${n} règles en cours`),
  ruleLast: 'dernière carte',
  ruleRemaining: (n) => (one(n) ? `encore ${n} carte` : `encore ${n} cartes`),
  endSips: (n) => (one(n) ? `${n} gorgée bue` : `${n} gorgées bues`),
  endDistribute: (n) => `${n} à distribuer`,
  ruleBadge: (n) => (one(n) ? `Règle pendant ${n} carte` : `Règle pendant ${n} cartes`),
  duration: (n) => (one(n) ? `${n} carte` : `${n} cartes`),
  notPlayed: (e) => `Pas jouée : ${e}`,
  shareIntro: "Mes cartes Abwar, à coller dans l'appli (Mes cartes, puis Importer) :",
  copied: 'Message copié : colle-le dans une conversation.',
  copyFailed: "Impossible de copier le message.",
  imported: (n) => (one(n) ? `${n} carte ajoutée` : `${n} cartes ajoutées`),
  importedInvalid: (n) => `dont ${n} à corriger`,
  importedDuplicates: (n) => (one(n) ? `${n} déjà présente` : `${n} déjà présentes`),
  importNothingNew: 'Rien de nouveau : tu as déjà toutes ces cartes.',
  importFailed: 'Ce texte ne contient pas de cartes Abwar lisibles.',
  engineFailed: 'Le jeu n’a pas pu se charger. Vérifie ta connexion et réessaie.',
  helpPoints: [
    '« Un joueur » place un joueur tiré au hasard dans la partie. Plusieurs joueurs dans une même carte sont toujours des personnes différentes (3 au maximum).',
    '« Des gorgées » place un nombre de gorgées qui dépend de la difficulté choisie au début de la partie.',
    '« Règle qui dure » garde la carte dans la colonne des règles pendant le nombre de cartes choisi.',
    '« Partager mes cartes » les envoie par message. Ton pote copie ce message, ouvre Mes cartes, touche Importer et colle.',
    'Après un import, rien à retoucher : les joueurs et les gorgées sont déjà dans les cartes.',
  ],
  previewPlayers: ['Paul', 'Léa', 'Max'],
};

function playersErrorText(e) {
  switch (e.type) {
    case 'EmptyName': return "Un joueur n'a pas de nom.";
    case 'Duplicate': return `« ${e.name} » est en double.`;
    case 'TooFew': return one(e.min) ? `Il faut au moins ${e.min} joueur.` : `Il faut au moins ${e.min} joueurs.`;
    default: return e.type;
  }
}

function draftErrorText(e) {
  switch (e.type) {
    case 'Empty': return 'la carte est vide.';
    case 'TooLong': return `Trop long : ${e.max} caractères au maximum.`;
    case 'TooManyPlayers': return `Pas plus de ${e.max} joueurs par carte.`;
    case 'MalformedTag': return `On dirait un marqueur abîmé : « ${e.fragment} ». Efface-le et utilise les boutons Un joueur ou Des gorgées.`;
    case 'BadDuration': return `Une règle dure de ${e.min} à ${e.max} cartes.`;
    default: return e.type;
  }
}

/* ---------- Outils ---------- */

const $ = (sel) => document.querySelector(sel);

function h(tag, props = {}, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props)) {
    if (v == null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k === 'text') el.textContent = v;
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const c of children.flat()) if (c != null) el.append(c);
  return el;
}

const ICONS = {
  close: 'M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  edit: 'M3 17.25V21h3.75L17.81 9.94l-3.75-3.75zM20.71 7.04a.996.996 0 0 0 0-1.41l-2.34-2.34a.996.996 0 0 0-1.41 0l-1.83 1.83 3.75 3.75z',
  delete: 'M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6zM19 4h-3.5l-1-1h-5l-1 1H5v2h14z',
};

function icon(name) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('class', 'ic');
  svg.setAttribute('aria-hidden', 'true');
  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  path.setAttribute('d', ICONS[name]);
  svg.append(path);
  return svg;
}

const store = {
  get(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      return raw == null ? fallback : JSON.parse(raw);
    } catch {
      return fallback;
    }
  },
  set(key, value) {
    try {
      if (value == null) localStorage.removeItem(key);
      else localStorage.setItem(key, JSON.stringify(value));
    } catch {
      // Stockage plein ou interdit (navigation privée) : la partie continue sans sauvegarde.
    }
  },
};

/** Texte de carte : les passages entre `**` sont soulignés et en gras. */
function setRich(el, text) {
  el.replaceChildren(...text.split('**').map((part, i) => (i % 2 ? h('strong', { text: part }) : part)));
}

/** Texte avec les marqueurs affichés en pastilles. */
function tagged(text, editable) {
  const out = [];
  let pos = 0;
  for (const m of text.matchAll(TAGS)) {
    out.push(document.createTextNode(text.slice(pos, m.index)));
    out.push(pill(m[0], editable));
    pos = m.index + m[0].length;
  }
  out.push(document.createTextNode(text.slice(pos)));
  return out;
}

function pill(tag, editable) {
  return h('span', {
    class: 'tag',
    'data-tag': tag,
    contenteditable: editable ? 'false' : null,
    text: tag === PLAYER_TAG ? 'joueur' : 'gorgées',
  });
}

const count = (text, tag) => text.split(tag).length - 1;
const nonBlank = (s) => s.trim() !== '';

/** Couleur de fond d'une carte : la sienne, ou la palette qui tourne. */
function cardColor(card, number) {
  let c = card?.backgroundColor;
  if (c) {
    if (/^#[0-9a-f]{8}$/i.test(c)) c = `#${c.slice(3)}${c.slice(1, 3)}`; // #AARRGGBB (Android) → #RRGGBBAA
    if (CSS.supports('color', c)) return c;
  }
  return CARD_BACKGROUNDS[number % CARD_BACKGROUNDS.length];
}

function setTheme(color) {
  $('meta[name="theme-color"]').setAttribute('content', color);
}

/* ---------- Moteur ---------- */

let E = null; // AbwarWeb, une fois chargé
let QUESTIONS = '';
let enginePromise = null;

function loadEngine() {
  if (!enginePromise) {
    const script = new Promise((resolve, reject) => {
      if (globalThis.engine) return resolve();
      const s = document.createElement('script');
      s.src = 'engine.js';
      s.onload = resolve;
      s.onerror = reject;
      document.head.append(s);
    });
    const questions = fetch('questions.json').then((r) => {
      if (!r.ok) throw new Error(`questions.json : ${r.status}`);
      return r.text();
    });
    enginePromise = Promise.all([script, questions]).then(([, q]) => {
      const api = globalThis.engine.AbwarWeb;
      E = typeof api.getInstance === 'function' ? api.getInstance() : api;
      QUESTIONS = q;
      return E;
    });
    enginePromise.catch(() => {
      enginePromise = null;
    });
  }
  return enginePromise;
}

async function withEngine() {
  try {
    return await loadEngine();
  } catch {
    alertDialog(T.engineFailed);
    return null;
  }
}

/* ---------- État ---------- */

const S = {
  screen: 'setup',
  names: [],
  players: [],
  length: 'NORMAL',
  custom: [],
  customLost: false,
  results: [],
};

/** Partie en cours. */
const G = {
  game: null,
  card: null,
  view: null,
  counted: [],
  lastNext: -Infinity,
  rowsKey: null,
  rows: new Map(),
  rulesKey: null,
  box: { w: 0, h: 0 },
};

function loadState() {
  const names = store.get(K.names, null);
  S.names = Array.isArray(names) && names.length ? names.map(String) : ['', '', ''];
  S.players = store.get(K.players, []);
  S.length = store.get(K.length, 'NORMAL');
  S.results = store.get(K.results, []);
  const raw = localStorage.getItem(K.custom);
  if (raw != null) {
    try {
      const list = JSON.parse(raw);
      if (!Array.isArray(list)) throw new Error('liste attendue');
      S.custom = list.map((d) => ({ text: String(d.text), durationCards: d.durationCards ?? null }));
    } catch {
      // Jamais écrasé : mis de côté, la liste repart de zéro.
      localStorage.setItem(`${K.custom}.illisible`, raw);
      localStorage.removeItem(K.custom);
      S.custom = [];
      S.customLost = true;
    }
  }
}

const saveNames = () => store.set(K.names, S.names);
const saveCustom = () => {
  store.set(K.custom, S.custom);
  S.customLost = false;
};

function recentIds() {
  return store.get(K.recent, []).flat();
}

function recordRecent(ids) {
  const list = Array.from(ids);
  if (!list.length) return;
  store.set(K.recent, [...store.get(K.recent, []), list].slice(-KEPT_GAMES));
}

/* ---------- Navigation ---------- */

const screens = ['setup', 'difficulty', 'game', 'end', 'cards'];

function go(target) {
  if (S.screen === 'game' && target !== 'game') closeSheet();
  S.screen = target;
  store.set(K.screen, target);
  for (const id of screens) document.getElementById(id).hidden = id !== target;
  if (target === 'setup') renderSetup();
  if (target === 'difficulty') renderDifficulty();
  if (target === 'end') renderEnd();
  if (target === 'cards') showCardList();
  if (target !== 'game') setTheme(THEME[target]);
  keepAwake(target === 'game');
  syncHistory();
}

/* Retour (geste ou bouton du navigateur) : ferme ce qui est ouvert, comme le retour Android. */
const dialog = $('#dialog');

function atRoot() {
  return S.screen === 'setup' && !dialog.open;
}

function syncHistory() {
  if (!atRoot() && !history.state?.abwar) history.pushState({ abwar: 1 }, '');
}

window.addEventListener('popstate', () => {
  onBack();
  syncHistory();
});

function onBack() {
  if (dialog.open) return closeDialog();
  if ($('#game').classList.contains('sheet-open')) return closeSheet();
  switch (S.screen) {
    case 'game': return askQuit();
    case 'cards': return $('#editor-view').hidden ? go('setup') : closeEditor(false);
    case 'difficulty':
    case 'end': return go('setup');
    default: return undefined;
  }
}

/* ---------- Dialogues ---------- */

function openDialog({ title, body = [], actions }) {
  const buttons = actions.map((a) =>
    h('button', { class: `btn-text${a.danger ? ' danger' : ''}`, type: 'button', text: a.label, onclick: a.onClick }),
  );
  dialog.replaceChildren(h('h2', { text: title }), h('div', { class: 'body' }, body), h('div', { class: 'actions' }, buttons));
  if (!dialog.open) dialog.showModal();
  syncHistory();
  return buttons;
}

function closeDialog() {
  if (dialog.open) dialog.close();
}

// Un tap hors du dialogue le ferme, comme onDismissRequest.
dialog.addEventListener('click', (e) => {
  if (e.target !== dialog) return;
  const r = dialog.getBoundingClientRect();
  if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) closeDialog();
});

function alertDialog(message) {
  openDialog({ title: 'ABWAR !', body: [h('p', { text: message })], actions: [{ label: 'OK', onClick: closeDialog }] });
}

/* ---------- Accueil ---------- */

const setupEl = $('#setup');

function renderSetup() {
  $('#player-fields').replaceChildren(...S.names.map((_, i) => fieldRow(i)));
  updateSetupTexts();
}

function updateSetupTexts() {
  $('#players-title').textContent = T.playersTitle(S.names.filter(nonBlank).length);
  $('#open-cards').textContent = T.myCards(S.custom.length);
}

function setPlayersError(error) {
  const el = $('#players-error');
  el.hidden = !error;
  el.textContent = error ? playersErrorText(error) : '';
}

function fieldRow(i) {
  const hint = T.playerHint(i + 1);
  const input = h('input', {
    class: 'field',
    type: 'text',
    placeholder: hint,
    'aria-label': hint,
    autocapitalize: 'words',
    autocomplete: 'off',
    autocorrect: 'off',
    spellcheck: 'false',
    enterkeyhint: 'next',
    maxlength: '40',
  });
  input.value = S.names[i];
  const remove = S.names.length > 1
    ? h('button', { class: 'icon-btn', type: 'button', 'aria-label': T.removePlayer(S.names[i] || hint) }, icon('close'))
    : null;
  input.addEventListener('input', () => {
    S.names[i] = input.value;
    setPlayersError(null);
    saveNames();
    updateSetupTexts();
    remove?.setAttribute('aria-label', T.removePlayer(input.value || hint));
  });
  input.addEventListener('keydown', (e) => {
    if (e.key !== 'Enter' || e.isComposing) return;
    e.preventDefault();
    const fields = [...document.querySelectorAll('#player-fields .field')];
    const next = fields[fields.indexOf(input) + 1];
    if (next) next.focus();
    else input.blur();
  });
  remove?.addEventListener('click', () => {
    S.names.splice(i, 1);
    setPlayersError(null);
    saveNames();
    renderSetup();
  });
  return h('div', { class: 'field-row' }, input, remove);
}

$('#add-player').addEventListener('click', () => {
  S.names.push('');
  saveNames();
  renderSetup();
  const fields = document.querySelectorAll('#player-fields .field');
  const last = fields[fields.length - 1];
  last.focus();
  last.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
});

$('#play').addEventListener('click', async () => {
  const api = await withEngine();
  if (!api) return;
  const names = S.names.filter(nonBlank);
  const error = api.validatePlayers(names);
  setPlayersError(error && JSON.parse(error));
  if (error) return;
  document.activeElement?.blur();
  S.players = names.map((n) => n.trim());
  store.set(K.players, S.players);
  go('difficulty');
});

$('#open-cards').addEventListener('click', () => {
  if (S.screen === 'setup') go('cards');
});

/* Clavier ouvert : la zone visible rétrécit nettement par rapport à sa hauteur pleine pour cette largeur. */
const fullHeights = new Map();

function updateKeyboard() {
  const vv = window.visualViewport;
  if (!vv) return;
  const width = Math.round(vv.width);
  const full = Math.max(fullHeights.get(width) ?? 0, vv.height);
  fullHeights.set(width, full);
  const typing = document.activeElement?.matches?.('#setup .field') ?? false;
  setupEl.classList.toggle('keyboard', typing && full - vv.height > 150);
}

window.visualViewport?.addEventListener('resize', updateKeyboard);
setupEl.addEventListener('focusin', () => setTimeout(updateKeyboard, 300));
setupEl.addEventListener('focusout', () => setTimeout(updateKeyboard, 50));

/* ---------- Difficulté ---------- */

function renderDifficulty() {
  for (const b of document.querySelectorAll('.segmented button')) {
    b.setAttribute('aria-checked', String(b.dataset.length === S.length));
  }
}

for (const b of document.querySelectorAll('.segmented button')) {
  b.addEventListener('click', () => {
    S.length = b.dataset.length;
    store.set(K.length, S.length);
    renderDifficulty();
  });
}

for (const b of document.querySelectorAll('.level')) {
  b.addEventListener('click', () => startGame(b.dataset.difficulty));
}

$('#difficulty-back').addEventListener('click', () => go('setup'));

/* ---------- Jeu ---------- */

const gameEl = $('#game');
const cardText = $('#card-text');
let starting = false;

async function startGame(difficulty) {
  if (S.screen !== 'difficulty' || starting) return;
  starting = true;
  try {
    const api = await withEngine();
    if (!api || !S.players.length) return;
    G.game = api.newGame(QUESTIONS, JSON.stringify(S.custom), S.players, difficulty, S.length, recentIds());
    G.card = null;
    G.counted = [];
    refreshView();
    persistGame();
    go('game');
    renderGame(false);
  } finally {
    starting = false;
  }
}

function refreshView() {
  G.view = JSON.parse(G.game.view());
}

function persistGame() {
  store.set(K.game, G.game ? { state: G.game.snapshot(), cardNumber: G.view.cardNumber, counted: G.counted } : null);
}

/** Carte suivante. Un second tap trop rapproché est ignoré, pour ne pas sauter une carte que personne n'a lue. */
function nextCard() {
  if (!G.game || S.screen !== 'game') return;
  const now = performance.now();
  if (now - G.lastNext < DOUBLE_TAP_MS) return;
  G.lastNext = now;
  const raw = G.game.next();
  if (raw == null) {
    finish();
    return;
  }
  G.card = JSON.parse(raw);
  G.counted = [];
  refreshView();
  persistGame();
  renderGame(true);
}

function finish() {
  recordRecent(G.game.drawnCardIds());
  S.results = JSON.parse(G.game.results());
  store.set(K.results, S.results);
  // « Rejouer » et « Changer les joueurs » repartent des joueurs présents en fin de partie.
  S.players = G.view.players.map((p) => p.name);
  S.names = [...S.players];
  store.set(K.players, S.players);
  saveNames();
  G.game = null;
  persistGame();
  go('end');
}

function quitGame() {
  if (G.game) recordRecent(G.game.drawnCardIds());
  G.game = null;
  G.card = null;
  persistGame();
  go('setup');
}

function renderGame(animate) {
  const card = G.card;
  const view = G.view;
  if (!view) return;
  const bg = cardColor(card, view.cardNumber);
  gameEl.style.backgroundColor = bg;
  setTheme(bg);

  const asset = $('#card-asset');
  if (card?.backgroundAsset) {
    asset.style.backgroundImage = `url("${encodeURI(card.backgroundAsset)}")`;
    asset.hidden = false;
  } else if (!asset.hidden) {
    asset.hidden = true;
    asset.style.backgroundImage = '';
  }

  const endless = view.totalCards == null;
  $('#quit').setAttribute('aria-label', endless ? 'Terminer' : 'Quitter');
  $('#counter').textContent = card ? (endless ? `${view.cardNumber}` : `${view.cardNumber} / ${view.totalCards}`) : '';

  const expired = $('#expired');
  expired.hidden = !card?.expiredRules.length;
  if (card?.expiredRules.length) expired.textContent = T.ruleEnded(card.expiredRules.map((t) => t.replaceAll('**', '')).join(' · '));

  setRich(cardText, card ? card.text : T.ready);
  fitText();
  if (animate) cardText.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 180, easing: 'ease-out' });
  renderPanel();
}

/**
 * Taille du texte calculée à partir de la place disponible (mesurée seulement quand la zone change
 * de taille) et de la longueur du texte : pas de mesure du texte à chaque carte.
 */
function fitText() {
  const { w, h: hgt } = G.box;
  if (!w || !hgt) return;
  const len = Math.max(cardText.textContent.length, 12);
  const size = Math.sqrt((w * hgt) / (len * 0.55 * 1.25 * 1.45));
  cardText.style.fontSize = `${Math.round(Math.min(34, Math.max(18, size)))}px`;
}

new ResizeObserver(([entry]) => {
  const r = entry.contentRect;
  G.box = { w: r.width - 32, h: r.height };
  fitText();
}).observe($('#card-box'));

function renderPanel() {
  const view = G.view;
  const card = G.card;
  const names = view.players.map((p) => p.name);
  const key = names.join('\n');
  if (key !== G.rowsKey) {
    G.rowsKey = key;
    G.rows = new Map(names.map((n) => [n, scoreRow(n)]));
    $('#scores').replaceChildren(...[...G.rows.values()].map((r) => r.li));
  }
  const sips = card?.countedSips ?? null;
  for (const p of view.players) {
    const row = G.rows.get(p.name);
    row.score.textContent = p.sips;
    row.sips.hidden = sips == null;
    if (sips != null) {
      const done = G.counted.includes(p.name);
      row.sips.textContent = done ? '✓' : `+${sips}`;
      row.sips.classList.toggle('done', done);
      row.sips.setAttribute('aria-label', done ? T.undoCardSips(sips, p.name) : T.addCardSips(sips, p.name));
    }
  }

  const rulesKey = JSON.stringify(view.rules);
  if (rulesKey !== G.rulesKey) {
    G.rulesKey = rulesKey;
    $('#rules-title').hidden = !view.rules.length;
    $('#rules').replaceChildren(
      ...view.rules.map((r) =>
        h('li', { class: 'rule' },
          h('p', { text: r.text }),
          h('p', { text: r.remainingCards === 0 ? T.ruleLast : T.ruleRemaining(r.remainingCards) })),
      ),
    );
    const badge = $('#rules-badge');
    badge.hidden = !view.rules.length;
    badge.textContent = view.rules.length;
    $('#panel-open').setAttribute('aria-label', view.rules.length ? `Scores · Règles, ${T.rulesBadge(view.rules.length)}` : 'Scores · Règles');
  }
}

/** Un appui long sur le nom fait partir le joueur ; en portrait, une croix le propose aussi. */
function scoreRow(name) {
  const nameEl = h('span', { class: 'name', text: name });
  longPress(nameEl, () => askLeave(name));
  const minus = h('button', { class: 'round minus', type: 'button', 'aria-label': T.removeSip(name), text: '−', onclick: () => changeSips(name, -1) });
  const score = h('span', { class: 'score' });
  const plus = h('button', { class: 'round plus', type: 'button', 'aria-label': T.addSip(name), text: '+', onclick: () => changeSips(name, 1) });
  const sips = h('button', { class: 'sips', type: 'button', onclick: () => countSips(name) });
  const leave = h('button', { class: 'icon-btn leave', type: 'button', 'aria-label': T.leavePlayer(name), onclick: () => askLeave(name) }, icon('close'));
  return { li: h('li', { class: 'score-row' }, nameEl, minus, score, plus, sips, leave), score, sips };
}

function longPress(el, action) {
  let timer = 0;
  let x = 0;
  let y = 0;
  const clear = () => {
    clearTimeout(timer);
    timer = 0;
  };
  el.addEventListener('pointerdown', (e) => {
    x = e.clientX;
    y = e.clientY;
    clear();
    timer = setTimeout(() => {
      timer = 0;
      action();
    }, 500);
  });
  el.addEventListener('pointermove', (e) => {
    if (Math.hypot(e.clientX - x, e.clientY - y) > 10) clear();
  });
  for (const type of ['pointerup', 'pointercancel', 'pointerleave']) el.addEventListener(type, clear);
  el.addEventListener('contextmenu', (e) => {
    e.preventDefault();
    if (timer) {
      clear();
      action();
    }
  });
}

function changeSips(name, delta) {
  if (!G.game) return;
  G.game.addSips(name, delta);
  refreshView();
  persistGame();
  renderPanel();
}

/** « +N » : ajoute les gorgées de la carte ; un second tap annule. */
function countSips(name) {
  const sips = G.card?.countedSips;
  if (!G.game || sips == null) return;
  const done = G.counted.includes(name);
  G.game.addSips(name, done ? -sips : sips);
  G.counted = done ? G.counted.filter((n) => n !== name) : [...G.counted, name];
  refreshView();
  persistGame();
  renderPanel();
}

function openSheet() {
  gameEl.classList.add('sheet-open');
  syncHistory();
}

function closeSheet() {
  gameEl.classList.remove('sheet-open');
}

$('#next').addEventListener('click', nextCard);
$('#quit').addEventListener('click', askQuit);
$('#panel-open').addEventListener('click', openSheet);
$('#sheet-scrim').addEventListener('click', closeSheet);
$('#sheet-handle').addEventListener('click', closeSheet);
$('#join').addEventListener('click', askJoin);
document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape' && gameEl.classList.contains('sheet-open') && !dialog.open) closeSheet();
});

function askQuit() {
  const endless = G.view?.totalCards == null;
  openDialog({
    title: endless ? 'Terminer la partie ?' : 'Quitter la partie ?',
    body: [h('p', { text: endless ? 'On passe au classement final.' : 'Les scores de la partie en cours seront perdus.' })],
    actions: [
      { label: 'Annuler', onClick: closeDialog },
      {
        label: endless ? 'Terminer' : 'Quitter',
        danger: true,
        onClick: () => {
          closeDialog();
          if (!G.game) return;
          if (endless) finish();
          else quitGame();
        },
      },
    ],
  });
}

function askJoin() {
  const input = h('input', {
    type: 'text',
    placeholder: 'Prénom',
    'aria-label': 'Prénom',
    autocapitalize: 'words',
    autocomplete: 'off',
    autocorrect: 'off',
    enterkeyhint: 'done',
    maxlength: '40',
  });
  const error = h('p', { class: 'field-error', hidden: true });
  const submit = () => {
    if (!input.value.trim() || !G.game) return;
    const failure = G.game.addPlayer(input.value);
    if (failure) {
      error.textContent = playersErrorText(JSON.parse(failure));
      error.hidden = false;
      input.classList.add('invalid');
      return;
    }
    closeDialog();
    refreshView();
    persistGame();
    renderPanel();
  };
  const [, confirm] = openDialog({
    title: 'Nouveau joueur',
    body: [input, error],
    actions: [{ label: 'Annuler', onClick: closeDialog }, { label: 'Ajouter', onClick: submit }],
  });
  confirm.disabled = true;
  input.addEventListener('input', () => {
    error.hidden = true;
    input.classList.remove('invalid');
    confirm.disabled = !input.value.trim();
  });
  input.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.isComposing) submit();
  });
  input.focus();
}

function askLeave(name) {
  const error = h('p', { class: 'dialog-error', hidden: true });
  const [, confirm] = openDialog({
    title: `${name} s'en va ?`,
    body: [h('p', { text: 'Il ou elle ne sera plus cité, mais garde son score au classement final.' }), error],
    actions: [
      { label: 'Annuler', onClick: closeDialog },
      {
        label: 'Faire partir',
        danger: true,
        onClick: () => {
          if (!G.game) return;
          const failure = G.game.removePlayer(name);
          if (failure) {
            error.textContent = playersErrorText(JSON.parse(failure));
            error.hidden = false;
            confirm.disabled = true;
            return;
          }
          closeDialog();
          G.counted = G.counted.filter((n) => n !== name);
          refreshView();
          persistGame();
          renderPanel();
        },
      },
    ],
  });
}

/* Écran allumé pendant la partie, quand le navigateur le permet. */
let wakeLock = null;

async function keepAwake(on) {
  if (!('wakeLock' in navigator)) return;
  if (on && !wakeLock && document.visibilityState === 'visible') {
    try {
      wakeLock = await navigator.wakeLock.request('screen');
      wakeLock.addEventListener('release', () => {
        wakeLock = null;
      });
      if (S.screen !== 'game') keepAwake(false);
    } catch {
      wakeLock = null;
    }
  } else if (!on && wakeLock) {
    const lock = wakeLock;
    wakeLock = null;
    lock.release().catch(() => {});
  }
}

document.addEventListener('visibilitychange', () => keepAwake(S.screen === 'game'));

/* ---------- Fin ---------- */

function renderEnd() {
  $('#ranking').replaceChildren(
    ...S.results.map((r, rank) =>
      h('li', { class: rank === 0 ? 'first' : null },
        h('span', { class: 'rank', text: `${rank + 1}.` }),
        h('span', { class: 'who', text: r.name }),
        h('span', { class: 'tally' }, T.endSips(r.sipsDrunk), h('b', { text: T.endDistribute(r.toDistribute) }))),
    ),
  );
}

$('#replay').addEventListener('click', () => go('difficulty'));
$('#change-players').addEventListener('click', () => go('setup'));

/* ---------- Mes cartes ---------- */

const editor = $('#editor');
const ED = { index: null, start: { text: '', durationCards: null }, lasting: false, duration: DEFAULT_DURATION, range: null };

function showCardList() {
  $('#editor-view').hidden = true;
  $('#card-list-view').hidden = false;
  renderCardList();
  if (!E) loadEngine().then(() => S.screen === 'cards' && renderCardList(), () => {});
}

function renderCardList() {
  const cards = S.custom;
  $('#cards-title').textContent = T.cardsTitle(cards.length);
  $('#cards-lost').hidden = !S.customLost;
  $('#cards-help').hidden = !cards.length;
  $('#share-cards').hidden = !cards.length;
  $('#cards-empty').hidden = cards.length > 0;
  $('#card-list').hidden = !cards.length;
  $('#card-list').replaceChildren(...cards.map((draft, i) => cardItem(draft, i)));
}

function validate(text, durationCards) {
  const error = E?.validateDraft(text, durationCards ?? 0);
  return error ? JSON.parse(error) : null;
}

function cardItem(draft, index) {
  const error = E ? validate(draft.text, draft.durationCards) : null;
  return h('li', { class: 'card-item' },
    h('div', {},
      h('p', { class: 'text' }, tagged(draft.text, false)),
      draft.durationCards ? h('p', { class: 'rule-badge', text: T.ruleBadge(draft.durationCards) }) : null,
      error ? h('p', { class: 'notice', text: T.notPlayed(draftErrorText(error)) }) : null),
    h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Modifier la carte', onclick: () => openEditor(index) }, icon('edit')),
    h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Supprimer la carte', onclick: () => deleteCard(index) }, icon('delete')));
}

function deleteCard(index) {
  const [removed] = S.custom.splice(index, 1);
  saveCustom();
  renderCardList();
  snack('Carte supprimée', {
    label: 'Annuler',
    run: () => {
      S.custom.splice(Math.min(index, S.custom.length), 0, removed);
      saveCustom();
      renderCardList();
    },
  });
}

let snackTimer = 0;

function snack(message, action) {
  const el = $('#snackbar');
  el.querySelector('span').textContent = message;
  const button = el.querySelector('button');
  button.hidden = !action;
  button.onclick = action ? () => {
    hideSnack();
    action.run();
  } : null;
  if (action) button.textContent = action.label;
  el.hidden = false;
  clearTimeout(snackTimer);
  snackTimer = setTimeout(hideSnack, action ? 10000 : 4000);
}

function hideSnack() {
  clearTimeout(snackTimer);
  $('#snackbar').hidden = true;
}

function helpList() {
  return h('ul', { class: 'help-points' }, T.helpPoints.map((p) => h('li', { text: p })));
}

$('.cards-empty .help-points').replaceWith(helpList());
$('#cards [data-back]').addEventListener('click', () => go('setup'));
$('#cards-help').addEventListener('click', () => {
  openDialog({ title: 'Comment ça marche', body: [helpList()], actions: [{ label: 'Compris', onClick: closeDialog }] });
});
$('#new-card').addEventListener('click', () => openEditor(null));
$('#share-cards').addEventListener('click', shareCards);
$('#import-cards').addEventListener('click', () => askImport());

async function shareCards() {
  const api = await withEngine();
  if (!api || !S.custom.length) return;
  const text = `${T.shareIntro}\n\n${api.encodeCustom(JSON.stringify(S.custom))}`;
  if (navigator.share) {
    try {
      await navigator.share({ text });
      return;
    } catch (e) {
      if (e.name === 'AbortError') return;
    }
  }
  try {
    await navigator.clipboard.writeText(text);
    snack(T.copied);
  } catch {
    snack(T.copyFailed);
  }
}

function askImport() {
  const area = h('textarea', { rows: '4', placeholder: 'Message à coller', 'aria-label': 'Message à coller', spellcheck: 'false' });
  const error = h('p', { class: 'field-error', hidden: true, text: T.importFailed });
  const paste = navigator.clipboard?.readText
    ? h('button', { class: 'btn-text paste', type: 'button', text: 'Coller' })
    : null;
  const [, confirm] = openDialog({
    title: 'Importer des cartes',
    body: [h('p', { text: "Colle ici le message reçu d'un ami. Les cartes que tu as déjà ne sont pas ajoutées deux fois." }), area, error, paste],
    actions: [
      { label: 'Annuler', onClick: closeDialog },
      {
        label: 'Importer',
        onClick: async () => {
          const api = await withEngine();
          if (!api) return;
          let incoming;
          try {
            incoming = JSON.parse(api.decodeCustom(area.value));
          } catch {
            error.hidden = false;
            area.classList.add('invalid');
            return;
          }
          const result = importDrafts(incoming);
          closeDialog();
          renderCardList();
          snack(importSummary(result));
        },
      },
    ],
  });
  confirm.disabled = true;
  const changed = () => {
    error.hidden = true;
    area.classList.remove('invalid');
    confirm.disabled = !area.value.trim();
  };
  area.addEventListener('input', changed);
  paste?.addEventListener('click', async () => {
    try {
      const text = await navigator.clipboard.readText();
      if (text) {
        area.value = text;
        changed();
      }
    } catch {
      area.focus();
    }
  });
}

/** Ajoute les cartes reçues, sans les doublons exacts (même texte, même durée). */
function importDrafts(incoming) {
  const keyOf = (d) => JSON.stringify([d.text.trim(), d.durationCards ?? null]);
  const known = new Set(S.custom.map(keyOf));
  let added = 0;
  let invalid = 0;
  for (const raw of incoming) {
    const draft = { text: raw.text.trim(), durationCards: raw.durationCards ?? null };
    const key = keyOf(draft);
    if (known.has(key)) continue;
    known.add(key);
    S.custom.push(draft);
    added++;
    if (validate(draft.text, draft.durationCards)) invalid++;
  }
  if (added) saveCustom();
  return { added, invalid, duplicates: incoming.length - added };
}

function importSummary(r) {
  if (!r.added) return T.importNothingNew;
  const parts = [T.imported(r.added)];
  if (r.invalid) parts.push(T.importedInvalid(r.invalid));
  if (r.duplicates) parts.push(T.importedDuplicates(r.duplicates));
  return parts.join(', ');
}

/* Éditeur : les marqueurs sont des pastilles non modifiables, effacées d'un bloc. */
try {
  editor.contentEditable = 'plaintext-only';
} catch {
  editor.contentEditable = 'true';
}

async function openEditor(index) {
  const api = await withEngine();
  if (!api || S.screen !== 'cards') return;
  hideSnack();
  ED.index = index;
  ED.start = index == null ? { text: '', durationCards: null } : { ...S.custom[index] };
  ED.lasting = ED.start.durationCards != null;
  ED.duration = ED.start.durationCards ?? DEFAULT_DURATION;
  ED.range = null;
  $('#editor-title').textContent = index == null ? 'NOUVELLE CARTE' : 'MODIFIER LA CARTE';
  editor.replaceChildren(...tagged(ED.start.text, true));
  $('#lasting').checked = ED.lasting;
  $('#card-list-view').hidden = true;
  $('#editor-view').hidden = false;
  $('#editor-view').scrollTop = 0;
  updateEditor();
  syncHistory();
}

/** Texte stocké : les pastilles redeviennent des marqueurs. */
function serialize(root) {
  let out = '';
  const walk = (node) => {
    for (const n of node.childNodes) {
      if (n.nodeType === Node.TEXT_NODE) out += n.data;
      else if (n.dataset?.tag) out += n.dataset.tag;
      else if (n.nodeName === 'BR') out += '\n';
      else if (n.nodeType === Node.ELEMENT_NODE) {
        if ((n.nodeName === 'DIV' || n.nodeName === 'P') && out && !out.endsWith('\n')) out += '\n';
        walk(n);
      }
    }
  };
  walk(root);
  return out.replace(/\u00a0/g, ' ');
}

function editorText() {
  return serialize(editor).replace(/\n$/, '');
}

/** Un marqueur tapé à la main devient une pastille ; le curseur reste à sa place. */
function pillify() {
  const sel = getSelection();
  const caretNode = sel.rangeCount ? sel.anchorNode : null;
  const caretOffset = sel.rangeCount ? sel.anchorOffset : 0;
  let target = null;
  const walker = document.createTreeWalker(editor, NodeFilter.SHOW_TEXT);
  const nodes = [];
  while (walker.nextNode()) if (!walker.currentNode.parentElement.closest('.tag')) nodes.push(walker.currentNode);
  for (const node of nodes) {
    if (!node.data.includes('%plr%') && !node.data.includes('%gog%')) continue;
    let caret = node === caretNode ? caretOffset : -1;
    const frag = document.createDocumentFragment();
    let pos = 0;
    for (const m of node.data.matchAll(TAGS)) {
      const before = document.createTextNode(node.data.slice(pos, m.index));
      frag.append(before, pill(m[0], true));
      if (caret >= pos && caret <= m.index) target = [before, caret - pos];
      pos = m.index + m[0].length;
      if (caret > m.index && caret < pos) caret = pos;
    }
    const rest = document.createTextNode(node.data.slice(pos));
    frag.append(rest);
    if (caret >= pos) target = [rest, caret - pos];
    node.replaceWith(frag);
  }
  if (target) {
    const r = document.createRange();
    r.setStart(target[0], target[1]);
    r.collapse(true);
    sel.removeAllRanges();
    sel.addRange(r);
  }
}

/** Insère un marqueur au curseur, entouré d'espaces si un mot le touche. */
function insertTag(tag) {
  const sel = getSelection();
  let range = ED.range && editor.contains(ED.range.startContainer) ? ED.range : null;
  if (!range) {
    range = document.createRange();
    range.selectNodeContents(editor);
    range.collapse(false);
  }
  range.deleteContents();
  const head = document.createRange();
  head.setStart(editor, 0);
  head.setEnd(range.startContainer, range.startOffset);
  const tail = document.createRange();
  tail.setStart(range.endContainer, range.endOffset);
  tail.setEnd(editor, editor.childNodes.length);
  const before = serialize(head.cloneContents());
  const after = serialize(tail.cloneContents());
  const word = /[\p{L}\p{N}]/u;
  const lead = word.test(before.slice(-1)) ? ' ' : '';
  const trail = after === '' || word.test(after[0]) ? ' ' : '';
  const end = document.createTextNode(trail);
  const frag = document.createDocumentFragment();
  if (lead) frag.append(lead);
  frag.append(pill(tag, true), end);
  range.insertNode(frag);
  editor.focus({ preventScroll: true });
  const caret = document.createRange();
  caret.setStart(end, trail.length);
  caret.collapse(true);
  sel.removeAllRanges();
  sel.addRange(caret);
  ED.range = caret.cloneRange();
  updateEditor();
}

document.addEventListener('selectionchange', () => {
  const sel = getSelection();
  if (sel.rangeCount && editor.contains(sel.anchorNode)) ED.range = sel.getRangeAt(0).cloneRange();
});

editor.addEventListener('input', (e) => {
  if (!e.isComposing) pillify();
  updateEditor();
});
editor.addEventListener('compositionend', () => {
  pillify();
  updateEditor();
});
editor.addEventListener('paste', (e) => {
  e.preventDefault();
  document.execCommand('insertText', false, e.clipboardData.getData('text/plain'));
});
editor.addEventListener('drop', (e) => e.preventDefault());
editor.addEventListener('beforeinput', (e) => {
  if (e.inputType.startsWith('format')) e.preventDefault();
});

for (const [id, tag] of [['#chip-player', PLAYER_TAG], ['#chip-sips', SIPS_TAG]]) {
  const chip = $(id);
  // Le champ garde le focus (et le clavier reste ouvert) quand on touche une puce.
  chip.addEventListener('pointerdown', (e) => e.preventDefault());
  chip.addEventListener('mousedown', (e) => e.preventDefault());
  chip.addEventListener('click', () => insertTag(tag));
}

$('#lasting').addEventListener('change', (e) => {
  ED.lasting = e.target.checked;
  updateEditor();
});
$('#duration-minus').addEventListener('click', () => {
  ED.duration = Math.max(DURATION_MIN, ED.duration - 1);
  updateEditor();
});
$('#duration-plus').addEventListener('click', () => {
  ED.duration = Math.min(DURATION_MAX, ED.duration + 1);
  updateEditor();
});
$('#editor-back').addEventListener('click', () => closeEditor(false));
$('#save-card').addEventListener('click', saveCard);

function currentDraft() {
  return { text: editorText(), durationCards: ED.lasting ? ED.duration : null };
}

function updateEditor() {
  const draft = currentDraft();
  editor.classList.toggle('is-empty', draft.text === '' && !editor.querySelector('.tag'));
  $('#editor-length').textContent = `${draft.text.trim().length} / ${MAX_LENGTH}`;
  $('#chip-player').disabled = count(draft.text, PLAYER_TAG) >= MAX_PLAYERS_PER_CARD;
  $('#duration').hidden = !ED.lasting;
  $('#duration-value').textContent = T.duration(ED.duration);
  $('#duration-minus').disabled = ED.duration <= DURATION_MIN;
  $('#duration-plus').disabled = ED.duration >= DURATION_MAX;

  const error = validate(draft.text, draft.durationCards);
  $('#editor-preview').hidden = !!error;
  $('#editor-hint').hidden = error?.type !== 'Empty';
  const notice = $('#editor-error');
  notice.hidden = !error || error.type === 'Empty';
  if (error && error.type !== 'Empty') notice.textContent = draftErrorText(error);
  if (!error) {
    setRich($('#preview-text'), E.previewDraft(draft.text, previewNames(), PREVIEW_SIPS));
    const rule = $('#preview-rule');
    rule.hidden = !draft.durationCards;
    if (draft.durationCards) rule.textContent = T.ruleBadge(draft.durationCards);
  }
  $('#save-card').disabled = !!error;
}

/** Prénoms de l'accueil, complétés par des prénoms d'exemple pour remplir chaque `%plr%`. */
function previewNames() {
  const names = [];
  for (const n of S.names.map((s) => s.trim()).filter(Boolean)) {
    if (!names.some((x) => x.toLowerCase() === n.toLowerCase())) names.push(n);
  }
  for (const e of T.previewPlayers) if (!names.some((x) => x.toLowerCase() === e.toLowerCase())) names.push(e);
  return names.slice(0, MAX_PLAYERS_PER_CARD);
}

function editorChanged() {
  const d = currentDraft();
  return d.text.trim() !== ED.start.text.trim() || d.durationCards !== ED.start.durationCards;
}

function closeEditor(force) {
  if (!force && editorChanged()) {
    openDialog({
      title: 'Abandonner les modifications ?',
      actions: [
        { label: 'Continuer', onClick: closeDialog },
        {
          label: 'Abandonner',
          danger: true,
          onClick: () => {
            closeDialog();
            closeEditor(true);
          },
        },
      ],
    });
    return;
  }
  editor.blur();
  showCardList();
}

function saveCard() {
  const draft = currentDraft();
  const clean = { text: draft.text.trim(), durationCards: draft.durationCards };
  if (validate(clean.text, clean.durationCards)) return;
  if (ED.index == null) S.custom.push(clean);
  else S.custom[ED.index] = clean;
  saveCustom();
  closeEditor(true);
}

/* ---------- Démarrage ---------- */

async function restoreGame() {
  const saved = store.get(K.game, null);
  if (!saved?.state) return false;
  const api = await withEngine();
  if (!api) return false;
  try {
    G.game = api.restore(saved.state, QUESTIONS, JSON.stringify(S.custom));
    const current = G.game.current();
    G.card = current ? JSON.parse(current) : null;
    refreshView();
    G.counted = saved.cardNumber === G.view.cardNumber && Array.isArray(saved.counted) ? saved.counted : [];
    return true;
  } catch {
    G.game = null;
    store.set(K.game, null);
    return false;
  }
}

function boot() {
  loadState();
  let screen = store.get(K.screen, 'setup');
  if (!screens.includes(screen)) screen = 'setup';
  if (screen === 'difficulty' && !S.players.length) screen = 'setup';
  if (screen === 'end' && !S.results.length) screen = 'setup';
  if (screen === 'game') {
    // Écran de jeu affiché tout de suite ; la carte arrive avec le moteur.
    go('game');
    restoreGame().then((ok) => {
      if (ok) renderGame(false);
      else go('setup');
    });
  } else {
    go(screen);
  }
  loadEngine().catch(() => {});

  const idle = window.requestIdleCallback ?? ((fn) => setTimeout(fn, 1500));
  idle(() => {
    // Écran suivant prêt d'avance : l'iceberg est la plus grosse image.
    new Image().src = 'img/iceberg.webp';
    if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
  });
}

boot();
