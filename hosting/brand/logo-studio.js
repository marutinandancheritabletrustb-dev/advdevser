/* Dynamic Judiciary Logo Creator — Pure Client-Side Vector SVG + High-Res PNG Export */
(function () {
  "use strict";

  var STORAGE_KEY = "ha_logo_studio_v1";

  var DEFAULTS = {
    layout: "icon",          // icon | wordmark | stacked | seal
    shape: "classic_shield", // classic_shield | royal_shield | circle | octagon | hexagon | squircle | diamond | wreath_only | banner_crest | none
    emblem: "scales_pillar", // scales_pillar | scales | gavel | courthouse | book_scales | pillar | sword_scales | monogram | verified_shield | pen_nib
    border: "double",        // double | single | dotted | ornate | none
    laurel: "classic",       // none | classic | imperial
    bgStyle: "radial",       // solid | linear | radial | transparent
    bgPattern: "none",       // none | rays | lattice | vignette
    finish: "metallic",      // metallic | flat | bevel | glow
    previewMask: "squircle", // squircle | round | square
    primary: "#C9973B",
    highlight: "#F4DB95",
    shadow: "#7A5216",
    bg1: "#0D223E",
    bg2: "#050E1C",
    textColor: "#EED085",
    brandName: "HIRE ADVOCATE",
    tagline: "LEGAL MARKETPLACE",
    monogram: "HA",
    sealTop: "HIRE ADVOCATE • INDIA",
    sealBottom: "TRUSTED LEGAL MARKETPLACE",
    font: "'Cinzel', Georgia, serif",
    emblemScale: 100,
    shapeScale: 100,
    strokeWidth: 3.5,
    letterSpacing: 3,
    textScale: 100,
    glow: 25
  };

  var PALETTES = [
    { id: "sovereign", name: "Sovereign Navy", primary: "#C9973B", highlight: "#F5DC97", shadow: "#7A5216", bg1: "#102A4C", bg2: "#061121", textColor: "#F0D388" },
    { id: "obsidian", name: "Supreme Obsidian", primary: "#D8B467", highlight: "#FAF0C8", shadow: "#7E6024", bg1: "#1A1E28", bg2: "#07090D", textColor: "#EED79A" },
    { id: "emerald", name: "Judicial Emerald", primary: "#D4A24C", highlight: "#F8E5B0", shadow: "#7A571A", bg1: "#0E3C2C", bg2: "#051912", textColor: "#F2DA96" },
    { id: "maroon", name: "High Court Maroon", primary: "#E0B45A", highlight: "#FCEAB8", shadow: "#855E1C", bg1: "#4E1420", bg2: "#21070C", textColor: "#F5DDA0" },
    { id: "platinum", name: "Royal Slate", primary: "#CBD5E1", highlight: "#FFFFFF", shadow: "#64748B", bg1: "#25344A", bg2: "#0F172A", textColor: "#E2E8F0" },
    { id: "ivory", name: "Ivory Parchment", primary: "#0B1E3D", highlight: "#22467A", shadow: "#050E1E", bg1: "#FDFBF5", bg2: "#EFE8D6", textColor: "#0B1E3D" },
    { id: "copper", name: "Midnight Copper", primary: "#D98A5F", highlight: "#F7CCB0", shadow: "#7D4224", bg1: "#1D1B4B", bg2: "#0A0921", textColor: "#F2BC99" },
    { id: "pure_gold", name: "Black & 24K Gold", primary: "#F0C65A", highlight: "#FFF2BE", shadow: "#966D12", bg1: "#171717", bg2: "#040404", textColor: "#F7D97E" },
    { id: "teal", name: "Heritage Teal", primary: "#EAD8B1", highlight: "#FFFDF7", shadow: "#9A8357", bg1: "#11464D", bg2: "#062124", textColor: "#F4E8CC" },
    { id: "white_legal", name: "White Letterhead", primary: "#9C7324", highlight: "#D4A843", shadow: "#5C4010", bg1: "#FFFFFF", bg2: "#F2EFE8", textColor: "#0B1E3D" }
  ];

  var SHAPES = [
    { id: "classic_shield", label: "Classic Shield" },
    { id: "royal_shield", label: "Royal Crest" },
    { id: "circle", label: "Judicial Seal" },
    { id: "octagon", label: "Octagon Badge" },
    { id: "hexagon", label: "Hexagon Crest" },
    { id: "squircle", label: "App Squircle" },
    { id: "diamond", label: "Diamond" },
    { id: "wreath_only", label: "Laurel Ring" },
    { id: "banner_crest", label: "Ribbon Crest" },
    { id: "none", label: "No Frame" }
  ];

  var EMBLEMS = [
    { id: "scales_pillar", label: "Scales + Pillar" },
    { id: "scales", label: "Justice Scales" },
    { id: "gavel", label: "Court Gavel" },
    { id: "courthouse", label: "Courthouse" },
    { id: "book_scales", label: "Law Book" },
    { id: "pillar", label: "Ionic Pillar" },
    { id: "sword_scales", label: "Sword & Scales" },
    { id: "monogram", label: "Monogram (HA)" },
    { id: "verified_shield", label: "Verified Mark" },
    { id: "pen_nib", label: "Drafting Nib" }
  ];

  var LAYOUTS = [
    { id: "icon", label: "App Icon" },
    { id: "wordmark", label: "Horizontal" },
    { id: "stacked", label: "Stacked Crest" },
    { id: "seal", label: "Official Seal" }
  ];

  var state = loadState();

  function loadState() {
    try {
      var raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        return Object.assign({}, DEFAULTS, JSON.parse(raw));
      }
    } catch (e) {}
    return Object.assign({}, DEFAULTS);
  }

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (e) {}
  }

  function esc(str) {
    return String(str || "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function shapePath(id) {
    // Centered at (256, 256), fits roughly within 120..392 box
    switch (id) {
      case "classic_shield":
        return "M256,92 L374,126 L374,256 C374,334 324,386 256,422 C188,386 138,334 138,256 L138,126 Z";
      case "royal_shield":
        return "M256,82 C292,108 338,118 380,118 L372,248 C366,336 318,390 256,428 C194,390 146,336 140,248 L132,118 C174,118 220,108 256,82 Z";
      case "circle":
        return "M256,96 A160,160 0 1,0 256,416 A160,160 0 1,0 256,96 Z";
      case "octagon":
        return "M192,98 L320,98 L406,184 L406,328 L320,414 L192,414 L106,328 L106,184 Z";
      case "hexagon":
        return "M256,88 L398,170 L398,342 L256,424 L114,342 L114,170 Z";
      case "squircle":
        return "M160,96 H352 A64,64 0 0,1 416,160 V352 A64,64 0 0,1 352,416 H160 A64,64 0 0,1 96,352 V160 A64,64 0 0,1 160,96 Z";
      case "diamond":
        return "M256,84 L416,256 L256,428 L96,256 Z";
      case "banner_crest":
        return "M256,88 L368,124 L362,250 C356,318 312,366 256,396 C200,366 156,318 150,250 L144,124 Z";
      default:
        return "";
    }
  }

  function innerShapeScale(id) {
    return id === "diamond" ? 0.82 : 0.89;
  }

  function buildLaurelBranch(side, fillRef, imperial) {
    // Draws symmetrical curved laurel leaves along one side of the emblem
    var dir = side === "left" ? -1 : 1;
    var leaves = [];
    var count = imperial ? 9 : 6;
    for (var i = 0; i < count; i++) {
      var t = i / (count - 1);
      var angle = (Math.PI * 0.62) - t * (Math.PI * 0.56); // lower-center sweeping upward
      var r = imperial ? 176 : 112;
      var yShift = imperial ? 256 : 272;
      var cx = 256 + dir * Math.sin(angle) * r;
      var cy = yShift + Math.cos(angle) * r * (imperial ? 1.0 : 0.92);
      var rot = dir * ((t * 102) - 44);
      var lw = imperial ? 18 : 13;
      var lh = imperial ? 7.5 : 5.5;
      leaves.push(
        '<ellipse cx="' + cx.toFixed(1) + '" cy="' + cy.toFixed(1) + '" rx="' + lw + '" ry="' + lh + '" ' +
        'transform="rotate(' + rot.toFixed(1) + ' ' + cx.toFixed(1) + ' ' + cy.toFixed(1) + ')" fill="' + fillRef + '" />'
      );
      if (imperial) {
        var r2 = r - 17;
        var cx2 = 256 + dir * Math.sin(angle + 0.08) * r2;
        var cy2 = yShift + Math.cos(angle + 0.08) * r2;
        var rot2 = dir * ((t * 102) - 18);
        leaves.push(
          '<ellipse cx="' + cx2.toFixed(1) + '" cy="' + cy2.toFixed(1) + '" rx="13" ry="5.2" ' +
          'transform="rotate(' + rot2.toFixed(1) + ' ' + cx2.toFixed(1) + ' ' + cy2.toFixed(1) + ')" fill="' + fillRef + '" opacity="0.88" />'
        );
      }
    }
    return leaves.join("");
  }

  function buildEmblemSvg(id, fillRef, bgFill, opts) {
    // Draws crisp vector judicial emblem inside a 256x256 local space centered at (128,128)
    var sw = 4.2;
    switch (id) {
      case "scales_pillar":
        return (
          // Crossbeam
          '<path d="M52,78 C78,78 96,68 128,58 C160,68 178,78 204,78 L204,88 C178,88 158,78 128,70 C98,78 78,88 52,88 Z" fill="' + fillRef + '" />' +
          '<circle cx="128" cy="48" r="9" fill="' + fillRef + '" />' +
          '<rect x="122" y="54" width="12" height="32" rx="3" fill="' + fillRef + '" />' +
          // Chains & pans
          '<line x1="60" y1="84" x2="36" y2="146" stroke="' + fillRef + '" stroke-width="4.5" stroke-linecap="round"/>' +
          '<line x1="60" y1="84" x2="84" y2="146" stroke="' + fillRef + '" stroke-width="4.5" stroke-linecap="round"/>' +
          '<path d="M30,146 Q60,180 90,146 Z" fill="' + fillRef + '" />' +
          '<line x1="196" y1="84" x2="172" y2="146" stroke="' + fillRef + '" stroke-width="4.5" stroke-linecap="round"/>' +
          '<line x1="196" y1="84" x2="220" y2="146" stroke="' + fillRef + '" stroke-width="4.5" stroke-linecap="round"/>' +
          '<path d="M166,146 Q196,180 226,146 Z" fill="' + fillRef + '" />' +
          // Ionic Pillar
          '<rect x="96" y="88" width="64" height="14" rx="3" fill="' + fillRef + '" />' +
          '<circle cx="101" cy="106" r="8" fill="' + fillRef + '" />' +
          '<circle cx="155" cy="106" r="8" fill="' + fillRef + '" />' +
          '<rect x="104" y="108" width="48" height="80" fill="' + fillRef + '" />' +
          '<line x1="116" y1="114" x2="116" y2="182" stroke="' + bgFill + '" stroke-width="4" stroke-linecap="round"/>' +
          '<line x1="128" y1="114" x2="128" y2="182" stroke="' + bgFill + '" stroke-width="4" stroke-linecap="round"/>' +
          '<line x1="140" y1="114" x2="140" y2="182" stroke="' + bgFill + '" stroke-width="4" stroke-linecap="round"/>' +
          '<rect x="94" y="186" width="68" height="12" rx="3" fill="' + fillRef + '" />' +
          '<rect x="82" y="200" width="92" height="14" rx="3" fill="' + fillRef + '" />'
        );

      case "scales":
        return (
          '<path d="M44,74 H212 V86 H44 Z" fill="' + fillRef + '" />' +
          '<circle cx="44" cy="80" r="9" fill="' + fillRef + '" />' +
          '<circle cx="212" cy="80" r="9" fill="' + fillRef + '" />' +
          '<path d="M128,34 L138,52 H118 Z" fill="' + fillRef + '" />' +
          '<rect x="120" y="52" width="16" height="144" rx="4" fill="' + fillRef + '" />' +
          '<line x1="50" y1="84" x2="26" y2="148" stroke="' + fillRef + '" stroke-width="5"/>' +
          '<line x1="50" y1="84" x2="74" y2="148" stroke="' + fillRef + '" stroke-width="5"/>' +
          '<path d="M18,148 Q50,188 82,148 Z" fill="' + fillRef + '" />' +
          '<line x1="206" y1="84" x2="182" y2="148" stroke="' + fillRef + '" stroke-width="5"/>' +
          '<line x1="206" y1="84" x2="230" y2="148" stroke="' + fillRef + '" stroke-width="5"/>' +
          '<path d="M174,148 Q206,188 238,148 Z" fill="' + fillRef + '" />' +
          '<path d="M90,194 H166 L180,214 H76 Z" fill="' + fillRef + '" />'
        );

      case "gavel":
        return (
          '<g transform="rotate(-42 128 118)">' +
            '<rect x="86" y="42" width="84" height="44" rx="6" fill="' + fillRef + '" />' +
            '<rect x="78" y="36" width="100" height="14" rx="5" fill="' + fillRef + '" />' +
            '<rect x="78" y="78" width="100" height="14" rx="5" fill="' + fillRef + '" />' +
            '<rect x="119" y="90" width="18" height="114" rx="8" fill="' + fillRef + '" />' +
          '</g>' +
          '<rect x="64" y="190" width="128" height="16" rx="5" fill="' + fillRef + '" />' +
          '<rect x="48" y="208" width="160" height="18" rx="6" fill="' + fillRef + '" />'
        );

      case "courthouse":
        return (
          '<polygon points="128,36 28,96 228,96" fill="' + fillRef + '" />' +
          '<polygon points="128,54 60,92 196,92" fill="' + bgFill + '" opacity="0.55" />' +
          '<rect x="38" y="100" width="180" height="14" rx="3" fill="' + fillRef + '" />' +
          '<rect x="52" y="118" width="22" height="72" rx="2" fill="' + fillRef + '" />' +
          '<rect x="94" y="118" width="22" height="72" rx="2" fill="' + fillRef + '" />' +
          '<rect x="140" y="118" width="22" height="72" rx="2" fill="' + fillRef + '" />' +
          '<rect x="182" y="118" width="22" height="72" rx="2" fill="' + fillRef + '" />' +
          '<rect x="38" y="192" width="180" height="14" rx="3" fill="' + fillRef + '" />' +
          '<rect x="24" y="208" width="208" height="16" rx="4" fill="' + fillRef + '" />'
        );

      case "book_scales":
        return (
          '<path d="M36,112 C68,98 104,102 128,120 C152,102 188,98 220,112 L220,204 C188,190 152,194 128,212 C104,194 68,190 36,204 Z" fill="' + fillRef + '" />' +
          '<path d="M128,122 V208" stroke="' + bgFill + '" stroke-width="5" />' +
          '<rect x="122" y="34" width="12" height="66" rx="3" fill="' + fillRef + '" />' +
          '<rect x="74" y="50" width="108" height="10" rx="3" fill="' + fillRef + '" />' +
          '<line x1="78" y1="58" x2="62" y2="88" stroke="' + fillRef + '" stroke-width="4"/>' +
          '<line x1="78" y1="58" x2="94" y2="88" stroke="' + fillRef + '" stroke-width="4"/>' +
          '<path d="M56,88 Q78,108 100,88 Z" fill="' + fillRef + '" />' +
          '<line x1="178" y1="58" x2="162" y2="88" stroke="' + fillRef + '" stroke-width="4"/>' +
          '<line x1="178" y1="58" x2="194" y2="88" stroke="' + fillRef + '" stroke-width="4"/>' +
          '<path d="M156,88 Q178,108 200,88 Z" fill="' + fillRef + '" />'
        );

      case "pillar":
        return (
          '<rect x="68" y="42" width="120" height="22" rx="5" fill="' + fillRef + '" />' +
          '<circle cx="72" cy="70" r="15" fill="' + fillRef + '" />' +
          '<circle cx="184" cy="70" r="15" fill="' + fillRef + '" />' +
          '<rect x="86" y="72" width="84" height="114" rx="2" fill="' + fillRef + '" />' +
          '<line x1="102" y1="80" x2="102" y2="178" stroke="' + bgFill + '" stroke-width="6" stroke-linecap="round"/>' +
          '<line x1="128" y1="80" x2="128" y2="178" stroke="' + bgFill + '" stroke-width="6" stroke-linecap="round"/>' +
          '<line x1="154" y1="80" x2="154" y2="178" stroke="' + bgFill + '" stroke-width="6" stroke-linecap="round"/>' +
          '<rect x="70" y="186" width="116" height="16" rx="4" fill="' + fillRef + '" />' +
          '<rect x="52" y="204" width="152" height="18" rx="4" fill="' + fillRef + '" />'
        );

      case "sword_scales":
        return (
          '<polygon points="128,28 140,56 135,172 121,172 116,56" fill="' + fillRef + '" />' +
          '<rect x="74" y="168" width="108" height="12" rx="5" fill="' + fillRef + '" />' +
          '<rect x="120" y="180" width="16" height="32" rx="4" fill="' + fillRef + '" />' +
          '<circle cx="128" cy="216" r="11" fill="' + fillRef + '" />' +
          '<rect x="46" y="84" width="164" height="10" rx="4" fill="' + fillRef + '" />' +
          '<line x1="54" y1="92" x2="34" y2="140" stroke="' + fillRef + '" stroke-width="' + sw + '"/>' +
          '<line x1="54" y1="92" x2="74" y2="140" stroke="' + fillRef + '" stroke-width="' + sw + '"/>' +
          '<path d="M26,140 Q54,170 82,140 Z" fill="' + fillRef + '" />' +
          '<line x1="202" y1="92" x2="182" y2="140" stroke="' + fillRef + '" stroke-width="' + sw + '"/>' +
          '<line x1="202" y1="92" x2="222" y2="140" stroke="' + fillRef + '" stroke-width="' + sw + '"/>' +
          '<path d="M174,140 Q202,170 230,140 Z" fill="' + fillRef + '" />'
        );

      case "monogram":
        return (
          '<circle cx="128" cy="128" r="96" fill="none" stroke="' + fillRef + '" stroke-width="5" />' +
          '<text x="128" y="158" text-anchor="middle" font-family="' + opts.font + '" font-weight="700" font-size="108" letter-spacing="-2" fill="' + fillRef + '">' + esc((opts.monogram || "HA").slice(0, 3)) + '</text>'
        );

      case "verified_shield":
        return (
          '<path d="M128,36 L206,66 L206,132 C206,180 172,212 128,230 C84,212 50,180 50,132 L50,66 Z" fill="' + fillRef + '" />' +
          '<path d="M90,132 L116,158 L168,104" fill="none" stroke="' + bgFill + '" stroke-width="18" stroke-linecap="round" stroke-linejoin="round" />'
        );

      case "pen_nib":
        return (
          '<path d="M128,28 L194,146 L160,186 H96 L62,146 Z" fill="' + fillRef + '" />' +
          '<line x1="128" y1="28" x2="128" y2="126" stroke="' + bgFill + '" stroke-width="7" />' +
          '<circle cx="128" cy="126" r="14" fill="' + bgFill + '" />' +
          '<rect x="86" y="194" width="84" height="24" rx="6" fill="' + fillRef + '" />'
        );

      default:
        return "";
    }
  }

  function buildCrestGroup(opts, cx, cy, scaleFactor, idSuffix) {
    var gradId = "haMetal_" + idSuffix;
    var bgId = "haBg_" + idSuffix;
    var shadowFilter = opts.glow > 0
      ? ' filter="url(#haGlow_' + idSuffix + ')"'
      : "";
    var sPath = shapePath(opts.shape);
    var parts = [];
    var strokeW = Number(opts.strokeWidth) || 3;
    var outerBg = opts.bgStyle === "transparent" ? opts.bg1 : "url(#" + bgId + ")";

    // Laurel behind or flanking shield
    if (opts.laurel === "classic" && opts.shape !== "wreath_only") {
      parts.push('<g' + shadowFilter + '>' + buildLaurelBranch("left", "url(#" + gradId + ")", false) + buildLaurelBranch("right", "url(#" + gradId + ")", false) + '</g>');
    } else if (opts.laurel === "imperial" || opts.shape === "wreath_only") {
      parts.push('<g' + shadowFilter + '>' + buildLaurelBranch("left", "url(#" + gradId + ")", true) + buildLaurelBranch("right", "url(#" + gradId + ")", true) + '</g>');
    }

    // Outer frame shape
    if (sPath) {
      var shScale = (Number(opts.shapeScale) || 100) / 100;
      parts.push('<g transform="translate(256,256) scale(' + shScale.toFixed(3) + ') translate(-256,-256)"' + shadowFilter + '>');
      if (opts.finish === "bevel") {
        parts.push('<path d="' + sPath + '" fill="' + opts.shadow + '" transform="translate(0,4)" opacity="0.7" />');
      }
      var frameFill = opts.finish === "flat" ? outerBg : outerBg;
      parts.push('<path d="' + sPath + '" fill="' + frameFill + '" stroke="url(#' + gradId + ')" stroke-width="' + (strokeW * 2.1).toFixed(1) + '" stroke-linejoin="round" />');

      if (opts.border === "double") {
        var scIn = innerShapeScale(opts.shape);
        parts.push('<g transform="translate(256,256) scale(' + scIn + ') translate(-256,-256)">');
        parts.push('<path d="' + sPath + '" fill="none" stroke="url(#' + gradId + ')" stroke-width="' + Math.max(1.8, strokeW * 0.95).toFixed(1) + '" opacity="0.92" />');
        parts.push('</g>');
      } else if (opts.border === "dotted") {
        var scDot = innerShapeScale(opts.shape);
        parts.push('<g transform="translate(256,256) scale(' + scDot + ') translate(-256,-256)">');
        parts.push('<path d="' + sPath + '" fill="none" stroke="url(#' + gradId + ')" stroke-width="' + Math.max(2, strokeW * 1.1).toFixed(1) + '" stroke-dasharray="4 10" stroke-linecap="round" />');
        parts.push('</g>');
      } else if (opts.border === "ornate") {
        var scOrn = innerShapeScale(opts.shape);
        parts.push('<g transform="translate(256,256) scale(' + scOrn + ') translate(-256,-256)">');
        parts.push('<path d="' + sPath + '" fill="none" stroke="url(#' + gradId + ')" stroke-width="' + Math.max(2, strokeW * 1.0).toFixed(1) + '" opacity="0.9" />');
        parts.push('</g>');
        parts.push('<circle cx="256" cy="112" r="6" fill="url(#' + gradId + ')" />');
        parts.push('<circle cx="256" cy="400" r="6" fill="url(#' + gradId + ')" />');
        parts.push('<circle cx="152" cy="256" r="5" fill="url(#' + gradId + ')" />');
        parts.push('<circle cx="360" cy="256" r="5" fill="url(#' + gradId + ')" />');
      }

      if (opts.shape === "banner_crest") {
        parts.push('<path d="M126,356 Q256,396 386,356 L372,396 Q256,432 140,396 Z" fill="url(#' + gradId + ')" />');
        parts.push('<text x="256" y="395" text-anchor="middle" font-family="' + opts.font + '" font-size="22" font-weight="800" letter-spacing="3" fill="' + opts.bg1 + '">' + esc((opts.monogram || "LAW").slice(0, 8)) + '</text>');
      }
      parts.push('</g>');
    }

    // Center judicial emblem
    var eScale = ((Number(opts.emblemScale) || 100) / 100) * (opts.shape === "none" ? 1.25 : opts.shape === "banner_crest" ? 0.86 : 0.9);
    var eY = opts.shape === "banner_crest" ? 236 : 254;
    parts.push(
      '<g transform="translate(256,' + eY + ') scale(' + eScale.toFixed(3) + ') translate(-128,-128)"' +
      (opts.shape === "none" ? shadowFilter : "") + '>' +
      buildEmblemSvg(opts.emblem, "url(#" + gradId + ")", opts.bg1, opts) +
      '</g>'
    );

    return '<g transform="translate(' + cx + ',' + cy + ') scale(' + scaleFactor.toFixed(4) + ') translate(-256,-256)">' + parts.join("") + '</g>';
  }

  function buildBgPattern(w, h, opts, idSuffix) {
    if (opts.bgPattern === "rays") {
      var rays = [];
      var cx = w / 2, cy = h / 2, len = Math.max(w, h);
      for (var i = 0; i < 24; i++) {
        var a1 = (i * 15) * Math.PI / 180;
        var a2 = (i * 15 + 6) * Math.PI / 180;
        rays.push(
          '<polygon points="' + cx + ',' + cy + ' ' +
          (cx + Math.cos(a1) * len).toFixed(1) + ',' + (cy + Math.sin(a1) * len).toFixed(1) + ' ' +
          (cx + Math.cos(a2) * len).toFixed(1) + ',' + (cy + Math.sin(a2) * len).toFixed(1) + '" fill="' + opts.primary + '" opacity="0.06"/>'
        );
      }
      return rays.join("");
    }
    if (opts.bgPattern === "lattice") {
      return (
        '<defs><pattern id="haLat_' + idSuffix + '" width="36" height="36" patternUnits="userSpaceOnUse">' +
        '<path d="M18,0 L36,18 L18,36 L0,18 Z" fill="none" stroke="' + opts.primary + '" stroke-width="0.9" opacity="0.12" />' +
        '</pattern></defs><rect width="' + w + '" height="' + h + '" fill="url(#haLat_' + idSuffix + ')" />'
      );
    }
    if (opts.bgPattern === "vignette") {
      return '<rect width="' + w + '" height="' + h + '" fill="none" stroke="#000" stroke-width="' + Math.round(Math.min(w, h) * 0.14) + '" opacity="0.28" />';
    }
    return "";
  }

  function generateLogoSvg(opts, targetW, targetH, forceLayout, forceTransparent) {
    var layout = forceLayout || opts.layout;
    var isWide = layout === "wordmark";
    var w = targetW || (isWide ? 1024 : 512);
    var h = targetH || (isWide ? 500 : 512);
    var id = "p" + Math.floor(Math.random() * 1e6);
    var bgMode = forceTransparent ? "transparent" : opts.bgStyle;
    var metalGrad = opts.finish === "flat"
      ? '<linearGradient id="haMetal_' + id + '" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="' + opts.primary + '"/><stop offset="100%" stop-color="' + opts.primary + '"/></linearGradient>'
      : '<linearGradient id="haMetal_' + id + '" x1="0" y1="0" x2="1" y2="1">' +
          '<stop offset="0%" stop-color="' + opts.highlight + '"/>' +
          '<stop offset="42%" stop-color="' + opts.primary + '"/>' +
          '<stop offset="78%" stop-color="' + opts.shadow + '"/>' +
          '<stop offset="100%" stop-color="' + opts.highlight + '"/>' +
        '</linearGradient>';

    var bgGrad = bgMode === "solid"
      ? '<linearGradient id="haBg_' + id + '"><stop offset="0%" stop-color="' + opts.bg1 + '"/><stop offset="100%" stop-color="' + opts.bg1 + '"/></linearGradient>'
      : bgMode === "linear"
        ? '<linearGradient id="haBg_' + id + '" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="' + opts.bg1 + '"/><stop offset="100%" stop-color="' + opts.bg2 + '"/></linearGradient>'
        : '<radialGradient id="haBg_' + id + '" cx="50%" cy="38%" r="72%"><stop offset="0%" stop-color="' + opts.bg1 + '"/><stop offset="100%" stop-color="' + opts.bg2 + '"/></radialGradient>';

    var glowAmt = Math.max(0, Number(opts.glow) || 0) / 12;
    var filterDef = opts.glow > 0
      ? '<filter id="haGlow_' + id + '" x="-20%" y="-20%" width="140%" height="140%">' +
          '<feDropShadow dx="0" dy="4" stdDeviation="' + glowAmt.toFixed(1) + '" flood-color="' + (opts.finish === "glow" ? opts.primary : "#000000") + '" flood-opacity="' + (opts.finish === "glow" ? "0.55" : "0.42") + '"/>' +
        '</filter>'
      : "";

    var bgRect = bgMode === "transparent"
      ? ""
      : '<rect width="' + w + '" height="' + h + '" fill="url(#haBg_' + id + ')" />' + buildBgPattern(w, h, opts, id);

    var body = "";
    var ts = (Number(opts.textScale) || 100) / 100;
    var ls = Number(opts.letterSpacing) || 0;

    if (layout === "icon") {
      var icScale = Math.min(w, h) / 475;
      body = buildCrestGroup(opts, w / 2, h / 2, icScale, id);
    } else if (layout === "wordmark") {
      var crestScale = (h * 0.78) / 360;
      var crestX = w * 0.21;
      var crestY = h * 0.5;
      var textX = w * 0.38;
      var titleSize = Math.round(h * 0.128 * ts);
      var tagSize = Math.round(h * 0.044 * ts);
      body =
        buildCrestGroup(opts, crestX, crestY, crestScale, id) +
        '<text x="' + textX + '" y="' + Math.round(h * 0.48) + '" font-family="' + opts.font + '" font-size="' + titleSize + '" font-weight="700" letter-spacing="' + ls + '" fill="' + opts.textColor + '">' + esc(opts.brandName) + '</text>' +
        '<line x1="' + textX + '" y1="' + Math.round(h * 0.54) + '" x2="' + Math.round(w * 0.92) + '" y2="' + Math.round(h * 0.54) + '" stroke="url(#haMetal_' + id + ')" stroke-width="2.5" opacity="0.9" />' +
        '<text x="' + textX + '" y="' + Math.round(h * 0.64) + '" font-family="\'Plus Jakarta Sans\', Arial, sans-serif" font-size="' + tagSize + '" font-weight="600" letter-spacing="' + Math.max(2, ls * 1.6) + '" fill="' + opts.highlight + '" opacity="0.9">' + esc(opts.tagline) + '</text>';
    } else if (layout === "stacked") {
      var stScale = (Math.min(w, h) * 0.56) / 360;
      var stTitle = Math.round(w * 0.088 * ts);
      var stTag = Math.round(w * 0.032 * ts);
      body =
        buildCrestGroup(opts, w / 2, h * 0.38, stScale, id) +
        '<text x="' + (w / 2) + '" y="' + Math.round(h * 0.77) + '" text-anchor="middle" font-family="' + opts.font + '" font-size="' + stTitle + '" font-weight="700" letter-spacing="' + ls + '" fill="' + opts.textColor + '">' + esc(opts.brandName) + '</text>' +
        '<line x1="' + Math.round(w * 0.24) + '" y1="' + Math.round(h * 0.815) + '" x2="' + Math.round(w * 0.76) + '" y2="' + Math.round(h * 0.815) + '" stroke="url(#haMetal_' + id + ')" stroke-width="2" />' +
        '<text x="' + (w / 2) + '" y="' + Math.round(h * 0.885) + '" text-anchor="middle" font-family="\'Plus Jakarta Sans\', Arial, sans-serif" font-size="' + stTag + '" font-weight="600" letter-spacing="' + Math.max(2, ls * 1.5) + '" fill="' + opts.highlight + '">' + esc(opts.tagline) + '</text>';
    } else if (layout === "seal") {
      var sr = Math.min(w, h) * 0.42;
      var tr = sr * 0.82;
      var cx = w / 2, cy = h / 2;
      var topArc = "M " + (cx - tr) + "," + cy + " A " + tr + "," + tr + " 0 1,1 " + (cx + tr) + "," + cy;
      var botArc = "M " + (cx - tr) + "," + cy + " A " + tr + "," + tr + " 0 0,0 " + (cx + tr) + "," + cy;
      body =
        '<circle cx="' + cx + '" cy="' + cy + '" r="' + sr + '" fill="none" stroke="url(#haMetal_' + id + ')" stroke-width="6" />' +
        '<circle cx="' + cx + '" cy="' + cy + '" r="' + (sr * 0.94) + '" fill="none" stroke="url(#haMetal_' + id + ')" stroke-width="2" stroke-dasharray="4 6" />' +
        '<circle cx="' + cx + '" cy="' + cy + '" r="' + (sr * 0.70) + '" fill="none" stroke="url(#haMetal_' + id + ')" stroke-width="3" />' +
        '<defs><path id="haTop_' + id + '" d="' + topArc + '" /><path id="haBot_' + id + '" d="' + botArc + '" /></defs>' +
        '<text font-family="' + opts.font + '" font-size="' + Math.round(w * 0.048 * ts) + '" font-weight="700" letter-spacing="4" fill="' + opts.textColor + '">' +
          '<textPath href="#haTop_' + id + '" startOffset="50%" text-anchor="middle">' + esc(opts.sealTop || opts.brandName) + '</textPath>' +
        '</text>' +
        '<text font-family="\'Plus Jakarta Sans\', Arial, sans-serif" font-size="' + Math.round(w * 0.032 * ts) + '" font-weight="700" letter-spacing="3.5" fill="' + opts.highlight + '">' +
          '<textPath href="#haBot_' + id + '" startOffset="50%" text-anchor="middle">' + esc(opts.sealBottom || opts.tagline) + '</textPath>' +
        '</text>' +
        buildCrestGroup(opts, cx, cy, (sr * 1.12) / 360, id);
    }

    return (
      '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ' + w + ' ' + h + '" width="' + w + '" height="' + h + '">' +
      '<defs>' + metalGrad + bgGrad + filterDef + '</defs>' +
      bgRect + body +
      '</svg>'
    );
  }

  function showToast(msg) {
    var el = document.getElementById("studioToast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(function () { el.classList.remove("show"); }, 2200);
  }

  function renderPreview() {
    var viewport = document.getElementById("stageViewport");
    if (!viewport) return;
    var isWide = state.layout === "wordmark";
    viewport.classList.toggle("wide-mode", isWide);
    viewport.classList.remove("mask-round", "mask-squircle", "mask-square");
    if (!isWide) {
      viewport.classList.add("mask-" + (state.previewMask || "squircle"));
    }
    viewport.innerHTML = generateLogoSvg(state, isWide ? 1024 : 512, isWide ? 500 : 512);
    saveState();
  }

  function downloadSvg(filename) {
    var isWide = state.layout === "wordmark";
    var svg = generateLogoSvg(state, isWide ? 1024 : 512, isWide ? 500 : 512);
    var blob = new Blob([svg], { type: "image/svg+xml;charset=utf-8" });
    triggerDownload(blob, filename || "hire-advocate-custom.svg");
    showToast("SVG downloaded!");
  }

  function downloadPng(w, h, optsOverride) {
    optsOverride = optsOverride || {};
    var layout = optsOverride.layout || state.layout;
    var transparent = !!optsOverride.transparent;
    var roundMask = !!optsOverride.roundMask;
    var noAlpha = !!optsOverride.noAlpha;
    var filename = optsOverride.filename || ("hire-advocate-" + w + "x" + h + ".png");

    var svg = generateLogoSvg(state, w, h, layout, transparent);
    var blob = new Blob([svg], { type: "image/svg+xml;charset=utf-8" });
    var url = URL.createObjectURL(blob);
    var img = new Image();
    img.onload = function () {
      var canvas = document.createElement("canvas");
      canvas.width = w;
      canvas.height = h;
      var ctx = canvas.getContext("2d");
      if (noAlpha && !transparent) {
        ctx.fillStyle = state.bg1;
        ctx.fillRect(0, 0, w, h);
      }
      if (roundMask) {
        ctx.beginPath();
        ctx.arc(w / 2, h / 2, Math.min(w, h) / 2, 0, Math.PI * 2);
        ctx.closePath();
        ctx.clip();
      }
      ctx.drawImage(img, 0, 0, w, h);
      URL.revokeObjectURL(url);
      canvas.toBlob(function (pngBlob) {
        if (pngBlob) {
          triggerDownload(pngBlob, filename);
          showToast("Downloaded " + w + "×" + h + " PNG!");
        }
      }, "image/png");
    };
    img.onerror = function () {
      URL.revokeObjectURL(url);
      showToast("Export failed — try SVG download");
    };
    img.src = url;
  }

  function triggerDownload(blob, filename) {
    var a = document.createElement("a");
    var url = URL.createObjectURL(blob);
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(function () { URL.revokeObjectURL(url); }, 1500);
  }

  function buildUi() {
    // 1. Tabs
    document.querySelectorAll(".tab-btn").forEach(function (btn) {
      btn.addEventListener("click", function () {
        var target = btn.getAttribute("data-tab");
        document.querySelectorAll(".tab-btn").forEach(function (b) { b.classList.toggle("active", b === btn); });
        document.querySelectorAll(".tab-panel").forEach(function (p) { p.classList.toggle("active", p.id === "tab-" + target); });
      });
    });

    // 2. Preview mask chips
    document.querySelectorAll("[data-mask]").forEach(function (chip) {
      chip.addEventListener("click", function () {
        state.previewMask = chip.getAttribute("data-mask");
        syncMaskChips();
        renderPreview();
      });
    });

    // 3. Layout tiles
    var layoutGrid = document.getElementById("layoutGrid");
    layoutGrid.innerHTML = LAYOUTS.map(function (l) {
      return '<button type="button" class="opt-tile" data-layout="' + l.id + '">' + l.label + '</button>';
    }).join("");
    layoutGrid.querySelectorAll("[data-layout]").forEach(function (b) {
      b.addEventListener("click", function () {
        state.layout = b.getAttribute("data-layout");
        syncAllControls();
        renderPreview();
      });
    });

    // 4. Shape tiles with mini SVG icons
    var shapeGrid = document.getElementById("shapeGrid");
    shapeGrid.innerHTML = SHAPES.map(function (s) {
      var p = shapePath(s.id);
      var mini = p
        ? '<svg viewBox="64 64 384 384"><path d="' + p + '" fill="none" stroke="currentColor" stroke-width="24" stroke-linejoin="round"/></svg>'
        : (s.id === "wreath_only"
          ? '<svg viewBox="0 0 64 64"><circle cx="32" cy="32" r="22" fill="none" stroke="currentColor" stroke-width="5" stroke-dasharray="6 4"/></svg>'
          : '<svg viewBox="0 0 64 64"><path d="M16,16 L48,48 M48,16 L16,48" stroke="currentColor" stroke-width="5" stroke-linecap="round"/></svg>');
      return '<button type="button" class="opt-tile" data-shape="' + s.id + '">' + mini + '<span>' + s.label + '</span></button>';
    }).join("");
    shapeGrid.querySelectorAll("[data-shape]").forEach(function (b) {
      b.addEventListener("click", function () {
        state.shape = b.getAttribute("data-shape");
        syncAllControls();
        renderPreview();
      });
    });

    // 5. Emblem tiles with live vector thumbnails
    var emblemGrid = document.getElementById("emblemGrid");
    emblemGrid.innerHTML = EMBLEMS.map(function (e) {
      var mini = '<svg viewBox="0 0 256 256">' + buildEmblemSvg(e.id, "currentColor", "transparent", state) + '</svg>';
      return '<button type="button" class="opt-tile" data-emblem="' + e.id + '">' + mini + '<span>' + e.label + '</span></button>';
    }).join("");
    emblemGrid.querySelectorAll("[data-emblem]").forEach(function (b) {
      b.addEventListener("click", function () {
        state.emblem = b.getAttribute("data-emblem");
        syncAllControls();
        renderPreview();
      });
    });

    // 6. Borders, Laurel, BG Style, Pattern, Finish button groups
    bindChoiceGroup("borderGrid", "border");
    bindChoiceGroup("laurelGrid", "laurel");
    bindChoiceGroup("bgStyleGrid", "bgStyle");
    bindChoiceGroup("bgPatternGrid", "bgPattern");
    bindChoiceGroup("finishGrid", "finish");

    // 7. Palettes
    var palGrid = document.getElementById("paletteGrid");
    palGrid.innerHTML = PALETTES.map(function (p) {
      return (
        '<button type="button" class="palette-card" data-palette="' + p.id + '">' +
        '<span class="pal-dots">' +
          '<span class="pal-dot" style="background:' + p.bg1 + ';"></span>' +
          '<span class="pal-dot" style="background:' + p.primary + ';"></span>' +
          '<span class="pal-dot" style="background:' + p.highlight + ';"></span>' +
        '</span>' +
        '<span class="pal-name">' + p.name + '</span>' +
        '</button>'
      );
    }).join("");
    palGrid.querySelectorAll("[data-palette]").forEach(function (b) {
      b.addEventListener("click", function () {
        var pal = PALETTES.find(function (x) { return x.id === b.getAttribute("data-palette"); });
        if (!pal) return;
        state.primary = pal.primary;
        state.highlight = pal.highlight;
        state.shadow = pal.shadow;
        state.bg1 = pal.bg1;
        state.bg2 = pal.bg2;
        state.textColor = pal.textColor;
        syncAllControls();
        renderPreview();
        showToast("Applied: " + pal.name);
      });
    });

    // 8. Custom color pickers
    ["primary", "highlight", "shadow", "bg1", "bg2", "textColor"].forEach(function (key) {
      var input = document.getElementById("col_" + key);
      if (!input) return;
      input.addEventListener("input", function () {
        state[key] = input.value.toUpperCase();
        var hexSpan = document.getElementById("hex_" + key);
        if (hexSpan) hexSpan.textContent = state[key];
        renderPreview();
      });
    });

    // 9. Text inputs & Font
    ["brandName", "tagline", "monogram", "sealTop", "sealBottom"].forEach(function (key) {
      var el = document.getElementById("txt_" + key);
      if (!el) return;
      el.addEventListener("input", function () {
        state[key] = el.value;
        renderPreview();
      });
    });
    var fontSel = document.getElementById("sel_font");
    if (fontSel) {
      fontSel.addEventListener("change", function () {
        state.font = fontSel.value;
        renderPreview();
      });
    }

    // 10. Sliders
    [
      { id: "emblemScale", suffix: "%" },
      { id: "shapeScale", suffix: "%" },
      { id: "strokeWidth", suffix: "px" },
      { id: "letterSpacing", suffix: "px" },
      { id: "textScale", suffix: "%" },
      { id: "glow", suffix: "%" }
    ].forEach(function (cfg) {
      var el = document.getElementById("rng_" + cfg.id);
      if (!el) return;
      el.addEventListener("input", function () {
        state[cfg.id] = Number(el.value);
        var valEl = document.getElementById("val_" + cfg.id);
        if (valEl) valEl.textContent = el.value + cfg.suffix;
        renderPreview();
      });
    });

    // 11. Action buttons (Randomize, Swap Colors, Reset)
    document.getElementById("btnRandom").addEventListener("click", function () {
      var pal = PALETTES[Math.floor(Math.random() * PALETTES.length)];
      state.shape = SHAPES[Math.floor(Math.random() * SHAPES.length)].id;
      state.emblem = EMBLEMS[Math.floor(Math.random() * EMBLEMS.length)].id;
      state.laurel = ["none", "classic", "imperial"][Math.floor(Math.random() * 3)];
      state.border = ["double", "single", "dotted", "ornate"][Math.floor(Math.random() * 4)];
      state.bgPattern = ["none", "rays", "lattice", "vignette"][Math.floor(Math.random() * 4)];
      state.primary = pal.primary;
      state.highlight = pal.highlight;
      state.shadow = pal.shadow;
      state.bg1 = pal.bg1;
      state.bg2 = pal.bg2;
      state.textColor = pal.textColor;
      syncAllControls();
      renderPreview();
      showToast("New pro style: " + pal.name);
    });

    document.getElementById("btnSwap").addEventListener("click", function () {
      var oldBg = state.bg1;
      state.bg1 = state.primary;
      state.bg2 = state.shadow;
      state.primary = oldBg;
      state.textColor = oldBg;
      syncAllControls();
      renderPreview();
      showToast("Colors swapped!");
    });

    document.getElementById("btnReset").addEventListener("click", function () {
      state = Object.assign({}, DEFAULTS);
      syncAllControls();
      renderPreview();
      showToast("Reset to default");
    });

    // 12. Quick & Multi-size export buttons
    document.getElementById("expPlaystore").addEventListener("click", function () {
      downloadPng(512, 512, { layout: "icon", noAlpha: true, filename: "hire-advocate-custom-playstore-512x512.png" });
    });
    document.getElementById("expRound").addEventListener("click", function () {
      downloadPng(512, 512, { layout: "icon", roundMask: true, filename: "hire-advocate-custom-round-512x512.png" });
    });
    document.getElementById("expTransparent").addEventListener("click", function () {
      downloadPng(1024, 1024, { transparent: true, filename: "hire-advocate-custom-transparent-1024x1024.png" });
    });
    document.getElementById("expWordmark").addEventListener("click", function () {
      downloadPng(1024, 500, { layout: "wordmark", noAlpha: true, filename: "hire-advocate-custom-feature-1024x500.png" });
    });
    document.getElementById("expSvg").addEventListener("click", function () {
      downloadSvg("hire-advocate-custom-" + state.layout + ".svg");
    });

    document.querySelectorAll("[data-exp-size]").forEach(function (btn) {
      btn.addEventListener("click", function () {
        var spec = btn.getAttribute("data-exp-size").split("x");
        var w = parseInt(spec[0], 10);
        var h = parseInt(spec[1], 10);
        var l = btn.getAttribute("data-exp-layout") || (w > h * 1.4 ? "wordmark" : state.layout);
        var isRound = btn.getAttribute("data-exp-round") === "1";
        var isTrans = btn.getAttribute("data-exp-trans") === "1";
        downloadPng(w, h, {
          layout: l,
          roundMask: isRound,
          transparent: isTrans,
          noAlpha: !isRound && !isTrans,
          filename: "hire-advocate-custom-" + w + "x" + h + (isTrans ? "-transparent" : isRound ? "-round" : "") + ".png"
        });
      });
    });

    document.getElementById("btnCustomExport").addEventListener("click", function () {
      var w = Math.max(16, Math.min(2048, parseInt(document.getElementById("customW").value, 10) || 512));
      var h = Math.max(16, Math.min(2048, parseInt(document.getElementById("customH").value, 10) || 512));
      downloadPng(w, h, {
        layout: w > h * 1.4 ? "wordmark" : state.layout,
        filename: "hire-advocate-custom-" + w + "x" + h + ".png"
      });
    });

    syncAllControls();
    renderPreview();
  }

  function bindChoiceGroup(containerId, key) {
    var box = document.getElementById(containerId);
    if (!box) return;
    box.querySelectorAll("[data-val]").forEach(function (b) {
      b.addEventListener("click", function () {
        state[key] = b.getAttribute("data-val");
        syncAllControls();
        renderPreview();
      });
    });
  }

  function syncMaskChips() {
    document.querySelectorAll("[data-mask]").forEach(function (chip) {
      chip.classList.toggle("active", chip.getAttribute("data-mask") === state.previewMask);
    });
  }

  function syncAllControls() {
    syncMaskChips();
    document.querySelectorAll("[data-layout]").forEach(function (b) { b.classList.toggle("active", b.getAttribute("data-layout") === state.layout); });
    document.querySelectorAll("[data-shape]").forEach(function (b) { b.classList.toggle("active", b.getAttribute("data-shape") === state.shape); });
    document.querySelectorAll("[data-emblem]").forEach(function (b) { b.classList.toggle("active", b.getAttribute("data-emblem") === state.emblem); });

    ["border", "laurel", "bgStyle", "bgPattern", "finish"].forEach(function (key) {
      var box = document.getElementById(key + "Grid");
      if (!box) return;
      box.querySelectorAll("[data-val]").forEach(function (b) {
        b.classList.toggle("active", b.getAttribute("data-val") === state[key]);
      });
    });

    ["primary", "highlight", "shadow", "bg1", "bg2", "textColor"].forEach(function (key) {
      var inp = document.getElementById("col_" + key);
      var hx = document.getElementById("hex_" + key);
      if (inp) inp.value = state[key];
      if (hx) hx.textContent = String(state[key]).toUpperCase();
    });

    document.querySelectorAll("[data-palette]").forEach(function (b) {
      var pal = PALETTES.find(function (x) { return x.id === b.getAttribute("data-palette"); });
      b.classList.toggle("active", !!pal && pal.bg1.toUpperCase() === state.bg1.toUpperCase() && pal.primary.toUpperCase() === state.primary.toUpperCase());
    });

    ["brandName", "tagline", "monogram", "sealTop", "sealBottom"].forEach(function (key) {
      var el = document.getElementById("txt_" + key);
      if (el) el.value = state[key] || "";
    });
    var fontSel = document.getElementById("sel_font");
    if (fontSel) fontSel.value = state.font;

    [
      { id: "emblemScale", suffix: "%" },
      { id: "shapeScale", suffix: "%" },
      { id: "strokeWidth", suffix: "px" },
      { id: "letterSpacing", suffix: "px" },
      { id: "textScale", suffix: "%" },
      { id: "glow", suffix: "%" }
    ].forEach(function (cfg) {
      var el = document.getElementById("rng_" + cfg.id);
      var val = document.getElementById("val_" + cfg.id);
      if (el) el.value = state[cfg.id];
      if (val) val.textContent = state[cfg.id] + cfg.suffix;
    });
  }

  document.addEventListener("DOMContentLoaded", buildUi);
})();
