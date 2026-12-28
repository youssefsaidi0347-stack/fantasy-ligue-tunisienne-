# Fantasy Ligue Tunisienne — Version WEB PWA (React + Vite)

Application Web Progressive (PWA) séparée, installable depuis Google Chrome sur Android, construite à partir des données exactes de l'application Android native (**sans modifier ni supprimer le projet Android**).

## Contenu inclus
- **16 clubs officiels** avec leurs logos PNG (`/public/logos/`)
- **433 joueurs** réels avec prix fantasy TND individualisés et modifiables
- **30 journées (240 matchs)** : J1–J12 vérifiés, J13–J15 à venir, phase retour miroir J16–J30
- **Suivi LIVE réel** : API-Football v3 (`league=202`, `season=2026`, clé `VITE_API_FOOTBALL_KEY`) + secours TheSportsDB (`id=4828`) pour les scores finaux uniquement, affichage « Données indisponibles » si hors-ligne/non configuré
- **Barème Fantasy** : **+6 pts / but** et **+4 pts / passe décisive** (tous postes), déduplication persistante (`localStorage`)
- **Équipe 15 joueurs (100M TND)** : terrain interactif, formations, échanges, capitaine (×2), transferts, ligues privées, classement
- **Audio** : lecteur continu avec détection du blocage autoplay Chrome (« Activer la musique »), interrupteur ON/OFF, volume 0–100 %, import MP3 (« Football Soccer Stadium – Tunetank ») ou dépôt sous `public/audio/football_soccer_stadium.mp3`
- **PWA** : `manifest.json`, icônes `192×192`, `512×512`, `maskable-512`, `apple-touch-icon`, Service Worker (`sw.js`)

## Lancer et compiler en local
```bash
cd web-pwa
cp .env.example .env   # ajoutez votre clé VITE_API_FOOTBALL_KEY (optionnel)
npm install
npm run dev            # prévisualisation locale
npm run build          # build production dans web-pwa/dist
```

## Déployer sur une URL HTTPS publique (installable sur Android Chrome)
Déployez le dossier **`web-pwa/dist`** sur n'importe quel hébergeur HTTPS (Netlify, Vercel, Cloudflare Pages ou Firebase Hosting). Ouvrez l'URL HTTPS dans **Google Chrome sur Android** → bouton **« Installer »** ou menu **⋮ → Installer l'application / Ajouter à l'écran d'accueil**.
