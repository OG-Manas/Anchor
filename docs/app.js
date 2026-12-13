(() => {
  const root = document.documentElement;
  const toggle = document.getElementById("theme-toggle");

  // Theme toggle (Obsidian Dark / Calm Paper Light)
  const savedTheme = localStorage.getItem("anchor-site-theme");
  if (savedTheme === "light" || savedTheme === "dark") {
    root.setAttribute("data-theme", savedTheme);
  }

  const syncToggleLabel = () => {
    const isLight = root.getAttribute("data-theme") === "light";
    if (!toggle) return;
    toggle.setAttribute("aria-pressed", String(isLight));
    toggle.setAttribute("aria-label", isLight ? "Switch to dark mode" : "Switch to light mode");
  };

  syncToggleLabel();

  if (toggle) {
    toggle.addEventListener("click", () => {
      const next = root.getAttribute("data-theme") === "light" ? "dark" : "light";
      root.setAttribute("data-theme", next);
      localStorage.setItem("anchor-site-theme", next);
      syncToggleLabel();
    });
  }

  // Interactive preview budget chips
  const chips = document.querySelectorAll(".budget-chips .chip");
  const heroTime = document.getElementById("preview-hero-time");
  const subTime = document.getElementById("preview-sub-time");
  const progressBar = document.getElementById("preview-progress-bar");
  const usedSecs = 225; // 3m 45s demo usage

  const formatTime = (secs) => {
    const m = Math.floor(secs / 60);
    const s = String(secs % 60).padStart(2, "0");
    return `${m}m ${s}s`;
  };

  chips.forEach((chip) => {
    chip.addEventListener("click", () => {
      const mins = Number(chip.getAttribute("data-mins") || "10");
      chips.forEach((c) => c.classList.remove("is-selected"));
      chip.classList.add("is-selected");

      if (mins === 0) {
        if (heroTime) heroTime.textContent = "Blocked";
        if (subTime) subTime.textContent = "Reels, Shorts & TikTok blocked immediately";
        if (progressBar) {
          progressBar.style.width = "100%";
          progressBar.style.background = "var(--brand)";
        }
        return;
      }

      const limitSecs = mins * 60;
      const remaining = Math.max(0, limitSecs - usedSecs);
      const pct = Math.min(100, Math.round((usedSecs / limitSecs) * 100));

      if (heroTime) heroTime.textContent = `${formatTime(remaining)} left`;
      if (subTime) subTime.textContent = `${formatTime(usedSecs)} of ${mins}m used today`;
      if (progressBar) {
        progressBar.style.width = `${pct}%`;
        progressBar.style.background = remaining === 0 ? "var(--brand)" : "var(--primary)";
      }
    });
  });

  // Automatically resolve latest APK asset from GitHub Releases when available
  const downloadBtn = document.getElementById("download-apk-btn");
  const downloadLabel = document.getElementById("download-apk-label");
  const releaseMeta = document.getElementById("release-meta");

  fetch("https://api.github.com/repos/OG-Manas/Anchor/releases/latest", {
    headers: { Accept: "application/vnd.github+json" }
  })
    .then((res) => (res.ok ? res.json() : null))
    .then((release) => {
      if (!release || !Array.isArray(release.assets)) return;
      const apk = release.assets.find((a) => typeof a.name === "string" && a.name.endsWith(".apk"));
      if (!apk || !downloadBtn) return;

      downloadBtn.href = apk.browser_download_url;
      if (downloadLabel) {
        downloadLabel.textContent = `Download ${release.tag_name || "Latest"} APK`;
      }
      if (releaseMeta && typeof apk.size === "number") {
        const mb = (apk.size / (1024 * 1024)).toFixed(1);
        releaseMeta.innerHTML = `Android 8.0+ (API 26) &bull; <span class="mono">com.anchor.focus</span> &bull; ${release.tag_name || "v1.0.0"} (${mb} MB)`;
      }
    })
    .catch(() => {
      // Fallback remains https://github.com/OG-Manas/Anchor/releases/latest
    });
})();
