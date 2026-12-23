/* Hire Advocate — Lightweight Bilingual (EN / GU) Engine & App Link Router */
(function () {
  var STORAGE_KEY = "ha_site_lang";
  var APP_PACKAGE = "com.aistudio.hireadvocate.qrmvtx";

  function detectInitialLang() {
    try {
      var params = new URLSearchParams(window.location.search);
      var qp = params.get("lang");
      if (qp === "gu" || qp === "en") return qp;
      var saved = window.localStorage.getItem(STORAGE_KEY);
      if (saved === "gu" || saved === "en") return saved;
    } catch (e) { /* ignore storage errors */ }
    return "en";
  }

  function hasFirebaseActionParams() {
    try {
      var params = new URLSearchParams(window.location.search);
      var mode = params.get("mode");
      var code = params.get("oobCode");
      return Boolean(code || mode === "resetPassword" || mode === "verifyEmail" || mode === "verifyAndChangeEmail" || mode === "recoverEmail" || mode === "signIn");
    } catch (e) {
      return false;
    }
  }

  function buildAndroidIntentUrl() {
    var loc = window.location;
    var path = loc.pathname && loc.pathname !== "" ? loc.pathname : "/";
    return "intent://" + loc.host + path + loc.search + "#Intent;scheme=https;package=" + APP_PACKAGE + ";end";
  }

  function applyTranslations(lang) {
    var dict = window.HA_I18N || {};
    var bundle = dict[lang] || dict.en || {};
    document.documentElement.setAttribute("lang", lang);

    try {
      window.localStorage.setItem(STORAGE_KEY, lang);
    } catch (e) { /* ignore */ }

    var pageKey = document.body ? document.body.getAttribute("data-page-title") : null;
    if (pageKey && bundle[pageKey]) {
      document.title = bundle[pageKey];
    }

    var textNodes = document.querySelectorAll("[data-i18n]");
    for (var i = 0; i < textNodes.length; i++) {
      var el = textNodes[i];
      var key = el.getAttribute("data-i18n");
      if (bundle[key] !== undefined) {
        el.textContent = bundle[key];
      }
    }

    var htmlNodes = document.querySelectorAll("[data-i18n-html]");
    for (var j = 0; j < htmlNodes.length; j++) {
      var hel = htmlNodes[j];
      var hkey = hel.getAttribute("data-i18n-html");
      if (bundle[hkey] !== undefined) {
        hel.innerHTML = bundle[hkey];
      }
    }

    var attrNodes = document.querySelectorAll("[data-i18n-placeholder]");
    for (var k = 0; k < attrNodes.length; k++) {
      var ael = attrNodes[k];
      var akey = ael.getAttribute("data-i18n-placeholder");
      if (bundle[akey] !== undefined) {
        ael.setAttribute("placeholder", bundle[akey]);
      }
    }

    var toggleBtns = document.querySelectorAll("[data-lang-switch]");
    for (var b = 0; b < toggleBtns.length; b++) {
      var btn = toggleBtns[b];
      var target = btn.getAttribute("data-lang-switch");
      var isActive = target === lang;
      btn.classList.toggle("active", isActive);
      btn.setAttribute("aria-pressed", isActive ? "true" : "false");
    }
  }

  function setupInteractions() {
    var currentLang = detectInitialLang();

    if (hasFirebaseActionParams()) {
      document.documentElement.classList.add("action-link-mode");
    }

    applyTranslations(currentLang);

    var intentUrl = buildAndroidIntentUrl();
    var openLinks = document.querySelectorAll("[data-open-app]");
    for (var i = 0; i < openLinks.length; i++) {
      openLinks[i].setAttribute("href", intentUrl);
    }

    var copyBtn = document.getElementById("copyLinkBtn");
    if (copyBtn) {
      copyBtn.addEventListener("click", function () {
        var lang = document.documentElement.getAttribute("lang") || "en";
        var msg = lang === "gu" ? "લિંક કૉપી થઈ ગઈ! હવે એપમાં પેસ્ટ કરો." : "Link copied! Paste it inside the Hire Advocate app.";
        var feedback = document.getElementById("copyFeedback");
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(window.location.href).then(function () {
            if (feedback) feedback.textContent = msg;
          }).catch(function () {
            if (feedback) feedback.textContent = window.location.href;
          });
        } else if (feedback) {
          feedback.textContent = window.location.href;
        }
      });
    }

    var langBtns = document.querySelectorAll("[data-lang-switch]");
    for (var j = 0; j < langBtns.length; j++) {
      langBtns[j].addEventListener("click", function (ev) {
        var target = ev.currentTarget.getAttribute("data-lang-switch");
        if (target === "en" || target === "gu") {
          applyTranslations(target);
        }
      });
    }

    var menuBtn = document.getElementById("menuToggle");
    var drawer = document.getElementById("mobileDrawer");
    if (menuBtn && drawer) {
      menuBtn.addEventListener("click", function () {
        var isOpen = drawer.classList.toggle("open");
        menuBtn.setAttribute("aria-expanded", isOpen ? "true" : "false");
      });
      var drawerLinks = drawer.querySelectorAll("a");
      for (var d = 0; d < drawerLinks.length; d++) {
        drawerLinks[d].addEventListener("click", function () {
          drawer.classList.remove("open");
          menuBtn.setAttribute("aria-expanded", "false");
        });
      }
    }

    var faqButtons = document.querySelectorAll(".faq-q");
    for (var q = 0; q < faqButtons.length; q++) {
      faqButtons[q].addEventListener("click", function (ev) {
        var item = ev.currentTarget.closest(".faq-item");
        if (!item) return;
        var expanded = item.classList.toggle("open");
        ev.currentTarget.setAttribute("aria-expanded", expanded ? "true" : "false");
      });
    }

    var contactForm = document.getElementById("contactMailForm");
    if (contactForm) {
      contactForm.addEventListener("submit", function (ev) {
        ev.preventDefault();
        var name = (document.getElementById("cName").value || "").trim();
        var role = (document.getElementById("cRole").value || "Client").trim();
        var topic = (document.getElementById("cTopic").value || "General Support").trim();
        var message = (document.getElementById("cMsg").value || "").trim();
        var subject = encodeURIComponent("[Hire Advocate Support] " + topic + " (" + role + ")");
        var body = encodeURIComponent("Name: " + name + "\nRole: " + role + "\nTopic: " + topic + "\n\n" + message);
        window.location.href = "mailto:marutinandancheritabletrustb@gmail.com?subject=" + subject + "&body=" + body;
      });
    }
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", setupInteractions);
  } else {
    setupInteractions();
  }
})();
