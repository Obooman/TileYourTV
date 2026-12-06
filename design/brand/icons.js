// The tile of the "Tile Your TV" header, as SVG; it is also the logo and the launcher's own icon. Drawn in a
// 256 x 256 box, lit from the top left like the launcher's icons. The header's other two icons, the person and the
// television, are the launcher's own (design/icons/your.png and tv.png), placed by header.html.
// Used by header.html, logo.html and banner.html; exported with export.sh.
const DEFS = `
<defs>
  <filter id="soft" x="-30%" y="-30%" width="160%" height="170%">
    <feGaussianBlur in="SourceAlpha" stdDeviation="7"/><feOffset dx="3" dy="9"/>
    <feComponentTransfer><feFuncA type="linear" slope="0.34"/></feComponentTransfer>
    <feFlood flood-color="#3C280A"/><feComposite in2="SourceAlpha" operator="in" result="s"/>
    <feGaussianBlur in="SourceAlpha" stdDeviation="7" result="b"/><feOffset in="b" dx="3" dy="9" result="o"/>
    <feFlood flood-color="#3C280A" flood-opacity="0.34"/><feComposite in2="o" operator="in"/>
    <feMerge><feMergeNode/><feMergeNode in="SourceGraphic"/></feMerge>
  </filter>
  <linearGradient id="glaze" x1="0" y1="0" x2="0.3" y2="1"><stop offset="0" stop-color="#FFFFFF"/><stop offset="1" stop-color="#E9EEF4"/></linearGradient>
  <linearGradient id="tileSide" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C9D2DC"/><stop offset="1" stop-color="#9FAAB7"/></linearGradient>
  <linearGradient id="cobalt" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2F6BE0"/><stop offset="1" stop-color="#173F9E"/></linearGradient>
  <linearGradient id="gloss" x1="0" y1="0" x2="0.9" y2="1"><stop offset="0" stop-color="#FFFFFF" stop-opacity="0.42"/><stop offset="0.5" stop-color="#FFFFFF" stop-opacity="0.08"/><stop offset="0.51" stop-color="#FFFFFF" stop-opacity="0"/></linearGradient>
</defs>`;

// A glazed tile: white, with a cobalt border and a painted flower, the kind a wall of azulejos is made of.
const TILE = `
<g filter="url(#soft)">
  <rect x="40" y="44" width="176" height="176" rx="20" fill="url(#tileSide)"/>
  <rect x="40" y="36" width="176" height="176" rx="20" fill="url(#glaze)"/>
</g>
<rect x="54" y="50" width="148" height="148" rx="10" fill="none" stroke="url(#cobalt)" stroke-width="6"/>
<rect x="64" y="60" width="128" height="128" rx="5" fill="none" stroke="#2F6BE0" stroke-width="1.6" opacity="0.7"/>
<g fill="url(#cobalt)">
  <path d="M64 60 h30 a30 30 0 0 1 -30 30 z"/><path d="M192 60 v30 a30 30 0 0 1 -30 -30 z"/>
  <path d="M64 188 v-30 a30 30 0 0 1 30 30 z"/><path d="M192 188 h-30 a30 30 0 0 1 30 -30 z"/>
  <g transform="translate(128 124)">
    <ellipse rx="11" ry="34"/><ellipse rx="11" ry="34" transform="rotate(90)"/>
    <ellipse rx="8" ry="27" transform="rotate(45)" opacity="0.72"/><ellipse rx="8" ry="27" transform="rotate(135)" opacity="0.72"/>
  </g>
</g>
<circle cx="128" cy="124" r="9" fill="#FFFFFF"/><circle cx="128" cy="124" r="4.5" fill="#F2B43C"/>
<rect x="40" y="36" width="176" height="176" rx="20" fill="url(#gloss)"/>
<rect x="41" y="37" width="174" height="174" rx="19" fill="none" stroke="#FFFFFF" stroke-opacity="0.9" stroke-width="1.5"/>`;

// The logo is the tile on its own.
const LOGO = TILE;

function svg(body, size) {
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256" width="${size}" height="${size}">${DEFS}${body}</svg>`;
}
