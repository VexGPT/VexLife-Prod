// VexLife home. Reads what is published; decides nothing.
//   data/releases.json  formed at deploy from GitHub Releases (see docs/release/RELEASES.md);
//                       falls back to the public GitHub API when it is absent.
//   data/models.json    formed at deploy from the Product's model catalog and Mac profile.
//   data/walkthrough.json  the first-run steps (screenshots in walkthrough/<step>.png).
(function () {
  'use strict';

  var Repository = 'VexGPT/VexLife-Prod';
  var StableTag = /^v(\d+)\.(\d+)\.(\d+)$/;
  var MainTag = /^private-service-image-([0-9a-f]{40})$/;
  var MacCommand = /^vexlife-prod-bootstrap-darwin-arm64-[0-9a-f]{40}\.command$/;

  var byId = function (id) { return document.getElementById(id); };
  var text = function (tag, value, className) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    node.textContent = value;
    return node;
  };
  var gib = function (bytes) { return (Number(bytes) / 1073741824).toFixed(1) + ' GiB'; };
  var humanFileSize = function (bytes) {
    var size = Number(bytes);
    if (!isFinite(size) || size <= 0) return '';
    if (size >= 1000000000) return (size / 1000000000).toFixed(size >= 10000000000 ? 1 : 2).replace(/\.0+$/, '') + ' GB';
    if (size >= 1000000) return (size / 1000000).toFixed(size >= 100000000 ? 0 : 1).replace(/\.0$/, '') + ' MB';
    if (size >= 1000) return (size / 1000).toFixed(size >= 100000 ? 0 : 1).replace(/\.0$/, '') + ' KB';
    return Math.round(size) + ' B';
  };
  var day = function (iso) {
    var date = new Date(iso);
    return isNaN(date.getTime()) ? '' : date.toLocaleDateString(document.documentElement.lang || undefined, { year: 'numeric', month: 'short', day: 'numeric' });
  };
  var getJson = function (url) {
    return fetch(url, { headers: { accept: 'application/json' }, cache: 'no-store' }).then(function (response) {
      if (!response.ok) throw new Error('HTTP ' + response.status);
      return response.json();
    });
  };

  // Theme: Foundation dark is home; light is the person's choice, remembered on this browser.
  var toggle = byId('theme-toggle');
  var syncToggle = function () {
    var light = document.documentElement.getAttribute('data-theme') === 'foundation-light';

    // This exact control is moved into the shared Spiral. It remains the one Theme control and
    // renders the same current-theme glyph convention as Vextreme's stable Theme FAB.
    toggle.textContent = light ? '☀️' : '🌙';
    toggle.setAttribute('aria-label', 'Toggle dark / light theme');
    toggle.title = 'Toggle theme';
  };
  toggle.addEventListener('click', function (event) {
    event.stopPropagation();
    var next = document.documentElement.getAttribute('data-theme') === 'foundation-light' ? 'foundation' : 'foundation-light';
    document.documentElement.setAttribute('data-theme', next);
    try { localStorage.setItem('vexlife-theme', next); } catch (error) {}
    syncToggle();
  });
  syncToggle();

  // Releases --------------------------------------------------------------------------------

  var macAssetOf = function (assets, tag) {
    var preview = MainTag.exec(tag);
    var expected = StableTag.test(tag)
      ? 'VexLife-' + tag.slice(1) + '-macOS-AppleSilicon.dmg'
      : preview ? 'VexLife-Preview-' + preview[1].slice(0, 7) + '-macOS-AppleSilicon.dmg' : null;
    var dmg = expected && assets.filter(function (asset) {
      var validName = asset.name === expected || asset.name === 'VexLife-macOS-AppleSilicon.dmg';
      return validName && asset.url === 'https://github.com/' + Repository + '/releases/download/' + tag + '/' + asset.name;
    })[0];
    if (dmg) return { kind: 'dmg', name: dmg.name, size: dmg.size, url: dmg.url, sha256: dmg.sha256 || null };
    var command = assets.filter(function (asset) { return MacCommand.test(asset.name); })[0];
    if (command) return { kind: 'command', name: command.name, size: command.size, url: command.url, sha256: command.sha256 || null };
    return null;
  };

  // The GitHub API shape, normalized to the deploy snapshot's shape (without digests).
  var fromApi = function (list) {
    return {
      releases: list
        .filter(function (release) { return !release.draft; })
        .map(function (release) {
          var assets = (release.assets || []).map(function (asset) {
            return { name: asset.name, size: asset.size, url: asset.browser_download_url };
          });
          var stable = StableTag.test(release.tag_name) && !release.prerelease;
          var main = release.prerelease ? MainTag.exec(release.tag_name) : null;
          var sourceLines = (release.body || '').split(/\r?\n/).filter(function (line) { return line.indexOf('source-sha:') === 0; });
          var sourceLine = sourceLines.length === 1 && /^source-sha: ([0-9a-f]{40})$/.exec(sourceLines[0]);
          return {
            tag: release.tag_name,
            name: release.name || release.tag_name,
            channel: stable ? 'stable' : main ? 'main' : 'other',
            sourceSha: sourceLine ? sourceLine[1] : null,
            publishedAt: release.published_at,
            url: release.html_url,
            mac: macAssetOf(assets, release.tag_name)
          };
        })
    };
  };

  var fromSnapshot = function (snapshot) {
    return {
      formedAt: snapshot.formedAt,
      mainSha: snapshot.mainSha,
      releases: (snapshot.releases || []).map(function (release) {
        release.mac = macAssetOf(release.assets || [], release.tag);
        return release;
      })
    };
  };

  // Explicit update navigation must not silently resolve to a different public download.
  var requestedTag = new URLSearchParams(window.location.search).get('release');
  var exactMacRelease = function (catalog) {
    return catalog.releases.find(function (release) {
      return release.tag === requestedTag && release.mac && release.mac.kind === 'dmg' &&
        ((StableTag.test(release.tag) && release.channel === 'stable' && /^[0-9a-f]{40}$/.test(release.sourceSha || '')) ||
          (MainTag.test(release.tag) && release.channel === 'main' &&
            release.sourceSha === MainTag.exec(release.tag)[1])) &&
        release.url === 'https://github.com/' + Repository + '/releases/tag/' + release.tag;
    });
  };
  var loadReleases = function () {
    return getJson('data/releases.json')
      .then(fromSnapshot)
      .catch(function () {
        return getJson('https://api.github.com/repos/' + Repository + '/releases?per_page=100').then(fromApi);
      }).then(function (catalog) {
        if (requestedTag === null || exactMacRelease(catalog)) return catalog;
        if (!StableTag.test(requestedTag) && !MainTag.test(requestedTag)) return catalog;
        // The GitHub release may already exist while the generated Pages catalog is catching up.
        return getJson('https://api.github.com/repos/' + Repository + '/releases/tags/' + requestedTag)
          .then(function (release) {
            var exact = fromApi([release]);
            if (exactMacRelease(exact)) {
              catalog.releases = catalog.releases.filter(function (item) { return item.tag !== requestedTag; })
                .concat(exact.releases);
            }
            return catalog;
          }).catch(function () { return catalog; });
      });
  };

  var versionKey = function (tag) {
    var match = StableTag.exec(tag) || [0, 0, 0, 0];
    return Number(match[1]) * 1e6 + Number(match[2]) * 1e3 + Number(match[3]);
  };

  var renderMac = function (catalog) {
    var stable = catalog.releases
      .filter(function (release) { return release.channel === 'stable' && release.mac; })
      .sort(function (a, b) { return versionKey(b.tag) - versionKey(a.tag); });
    var mains = catalog.releases
      .filter(function (release) { return release.channel === 'main' && release.mac; })
      .sort(function (a, b) { return String(b.publishedAt).localeCompare(String(a.publishedAt)); });
    // Public download availability is intentionally singular: once a Stable exists,
    // expose only the newest Stable. Before the first Stable, expose only the newest Preview.
    // Historical releases remain immutable GitHub provenance, not current download choices.
    var choices = stable.length ? stable.slice(0, 1) : mains.slice(0, 1);
    if (requestedTag !== null) {
      var exact = exactMacRelease(catalog);
      choices = exact ? [exact] : [];
    }

    var select = byId('mac-version');
    var badge = byId('mac-badge');
    select.textContent = '';
    if (!choices.length) {
      select.append(text('option', requestedTag === null ? 'Nothing published yet' : 'Requested release unavailable'));
      select.disabled = true;
      badge.textContent = requestedTag === null ? 'Not published yet' : 'Unavailable';
      badge.className = 'badge badge-pending';
      byId('download-lede').textContent =
        requestedTag === null
          ? 'No public build has been published yet. A preview appears only when one is intentionally published; stable versions appear when a feature threshold is accepted.'
          : 'This exact update could not be verified right now. No different release has been selected. Please try again later.';
      return;
    }
    choices.forEach(function (release, index) {
      var label = release.channel === 'stable'
        ? release.tag + ' — Stable · ' + day(release.publishedAt)
        : 'Preview · ' + String(release.sourceSha || '').slice(0, 7) + ' · ' + day(release.publishedAt);
      var option = text('option', label);
      option.value = String(index);
      select.append(option);
    });
    select.disabled = false;

    var show = function () {
      var release = choices[Number(select.value) || 0];
      var mac = release.mac;
      var download = byId('mac-download');
      download.href = mac.url;
      download.removeAttribute('aria-disabled');
      var notes = byId('mac-notes');
      notes.href = release.url;
      notes.removeAttribute('aria-disabled');
      badge.textContent = release.channel === 'stable' ? 'Stable' : 'Preview';
      badge.className = 'badge ' + (release.channel === 'stable' ? 'badge-active' : 'badge-info');

      var facts = byId('mac-facts');
      facts.textContent = '';
      var fact = function (term, value, href) {
        facts.append(text('dt', term));
        var dd = document.createElement('dd');
        if (href) {
          var link = text('a', value);
          link.href = href;
          dd.append(link);
        } else {
          dd.textContent = value;
        }
        facts.append(dd);
      };
      fact('File', mac.name);
      if (mac.size) fact('Size', humanFileSize(mac.size));
      if (mac.sha256) fact('SHA-256', mac.sha256);
      if (release.sourceSha) fact('Source', release.sourceSha.slice(0, 12), 'https://github.com/' + Repository + '/commit/' + release.sourceSha);
      fact('Published', day(release.publishedAt));
      if (mac.kind === 'dmg') fact('Apple trust', 'Open-source build · not Developer ID signed or notarized');

      var next = byId('mac-next');
      next.textContent = '';
      if (mac.kind === 'dmg') {
        // The immediate "How to open" action beside Download owns the DMG guidance route.
        // Do not make a short-attention visitor cross metadata and a second instruction box.
        next.hidden = true;
      } else {
        next.hidden = false;
        next.append(text('p', 'After downloading', 'eyebrow'));
        var steps = document.createElement('ol');
        steps.append(text('li', 'Open Terminal (Applications → Utilities).'));
        var run = document.createElement('li');
        run.append(document.createTextNode('Run this. It checks the exact build it downloads, then opens the VexLife setup window:'));
        var command = 'bash ~/Downloads/' + mac.name;
        var row = document.createElement('div');
        row.className = 'command';
        row.append(text('code', command));
        var copy = text('button', 'Copy', 'control');
        copy.type = 'button';
        copy.addEventListener('click', function () {
          if (navigator.clipboard) navigator.clipboard.writeText(command).then(function () { copy.textContent = 'Copied'; }, function () {});
        });
        row.append(copy);
        run.append(row);
        steps.append(run);
        steps.append(text('li', 'This is a script while the signed VexLife app is prepared; macOS may not open it with a double-click because it is not yet notarized.'));
        next.append(steps);
      }
    };
    select.addEventListener('change', show);
    show();
  };

  var renderVersions = function (catalog) {
    var list = byId('version-list');
    list.textContent = '';
    catalog.releases
      .filter(function (release) { return release.channel === 'stable'; })
      .sort(function (a, b) { return versionKey(b.tag) - versionKey(a.tag); })
      .slice(0, 1)
      .forEach(function (release) {
        var item = document.createElement('li');
        var link = text('a', release.tag);
        link.href = release.url;
        item.append(link, document.createTextNode(' · ' + day(release.publishedAt) + (release.sourceSha ? ' · ' + release.sourceSha.slice(0, 7) : '')));
        list.append(item);
      });
    if (catalog.mainSha) {
      byId('footer-line').append(document.createTextNode(' · main @ ' + catalog.mainSha.slice(0, 7)));
    }
  };

  loadReleases()
    .then(function (catalog) {
      renderMac(catalog);
      renderVersions(catalog);
    })
    .catch(function () {
      var select = byId('mac-version');
      select.textContent = '';
      select.append(text('option', 'Versions could not be loaded'));
      byId('mac-badge').textContent = 'Unavailable';
      byId('download-lede').textContent = 'The list of versions could not be loaded right now. All builds are also on the GitHub Releases page.';
      var download = byId('mac-download');
      download.href = 'https://github.com/' + Repository + '/releases';
      download.textContent = 'Open GitHub Releases';
      if (requestedTag !== null) {
        byId('download-lede').textContent = 'The requested release could not be verified right now. No other download has been substituted.';
        download.removeAttribute('href');
        download.textContent = 'Requested release unavailable';
        download.setAttribute('aria-disabled', 'true');
      } else {
        download.removeAttribute('aria-disabled');
      }
    });


  // Visual guides ---------------------------------------------------------------------------
  var guideGroups = {};
  var guideState = { group: null, index: 0, opener: null };
  var guideDialog = byId('guide-dialog');
  var dialogStep = byId('guide-dialog-step');
  var dialogTitle = byId('guide-dialog-title');
  var dialogVisual = byId('guide-dialog-visual');
  var dialogCopy = byId('guide-dialog-copy');
  var dialogAction = byId('guide-dialog-action');
  var dialogPosition = byId('guide-dialog-position');
  var dialogPrev = byId('guide-dialog-prev');
  var dialogNext = byId('guide-dialog-next');

  var visualFor = function (step, large) {
    var visual = document.createElement('div');
    visual.className = large ? 'guide-placeholder guide-placeholder--large' : 'guide-placeholder';
    if (step.image) {
      var image = new Image();
      image.src = step.image;
      image.alt = step.alt || step.title;
      image.loading = large ? 'eager' : 'lazy';
      visual.className = large ? 'guide-image guide-image--large' : 'guide-image';
      visual.append(image);
    } else {
      visual.setAttribute('role', 'img');
      visual.setAttribute('aria-label', step.alt || ('Screenshot placeholder for ' + step.title));
      visual.append(text('span', step.placeholder || 'Screenshot placeholder', 'guide-placeholder-label'));
      visual.append(text('strong', step.title, 'guide-placeholder-title'));
    }
    return visual;
  };

  var renderDialog = function () {
    var steps = guideGroups[guideState.group] || [];
    var step = steps[guideState.index];
    if (!step) return;
    dialogStep.textContent = 'Step ' + String(guideState.index + 1).padStart(2, '0');
    dialogTitle.textContent = step.title;
    dialogVisual.textContent = '';
    dialogVisual.append(visualFor(step, true));
    dialogCopy.textContent = step.body || '';
    dialogAction.textContent = '';
    if (step.action && step.action.href) {
      var action = text('a', step.action.label, 'btn');
      action.href = step.action.href;
      dialogAction.append(action);
    }
    dialogPosition.textContent = (guideState.index + 1) + ' of ' + steps.length;
    dialogPrev.disabled = guideState.index === 0;
    dialogNext.disabled = guideState.index === steps.length - 1;
  };

  var openGuide = function (group, index, opener) {
    guideState = { group: group, index: index, opener: opener };
    renderDialog();
    if (guideDialog.showModal) guideDialog.showModal();
    else guideDialog.setAttribute('open', '');
  };

  var closeGuide = function () {
    if (guideDialog.close) guideDialog.close();
    else guideDialog.removeAttribute('open');
    if (guideState.opener) guideState.opener.focus();
  };

  byId('guide-dialog-close').addEventListener('click', closeGuide);
  dialogPrev.addEventListener('click', function () {
    if (guideState.index > 0) {
      guideState.index -= 1;
      renderDialog();
    }
  });
  dialogNext.addEventListener('click', function () {
    var steps = guideGroups[guideState.group] || [];
    if (guideState.index < steps.length - 1) {
      guideState.index += 1;
      renderDialog();
    }
  });
  guideDialog.addEventListener('click', function (event) {
    if (event.target === guideDialog) closeGuide();
  });
  guideDialog.addEventListener('keydown', function (event) {
    if (event.key === 'ArrowLeft' && !dialogPrev.disabled) dialogPrev.click();
    if (event.key === 'ArrowRight' && !dialogNext.disabled) dialogNext.click();
  });

  var guideCard = function (step, index, group) {
    var item = document.createElement('li');
    item.className = 'guide-step';
    var open = document.createElement('button');
    open.type = 'button';
    open.className = 'guide-step-open';
    open.setAttribute('aria-label', 'Enlarge step ' + (index + 1) + ': ' + step.title);
    open.append(visualFor(step, false));
    var caption = document.createElement('span');
    caption.className = 'guide-step-caption';
    caption.append(text('span', String(index + 1).padStart(2, '0'), 'guide-step-number'));
    caption.append(text('strong', step.title, 'guide-step-title'));
    caption.append(text('span', step.body || '', 'guide-step-copy'));
    caption.append(text('span', 'Select to enlarge', 'guide-step-enlarge'));
    open.append(caption);
    open.addEventListener('click', function () { openGuide(group, index, open); });
    item.append(open);
    if (step.action && step.action.href) {
      var action = text('a', step.action.label, 'btn btn-outline guide-step-action');
      action.href = step.action.href;
      item.append(action);
    }
    return item;
  };

  getJson('data/mac-download-route.json')
    .then(function (data) {
      var list = byId('mac-guide-steps');
      guideGroups.mac = (data.steps || []).map(function (step) {
        if (step.image) step.image = step.image;
        return step;
      });
      guideGroups.mac.forEach(function (step, index) {
        list.append(guideCard(step, index, 'mac'));
      });
    })
    .catch(function () {
      var list = byId('mac-guide-steps');
      list.append(text('li', 'The Mac setup guide could not be loaded.', 'muted'));
    });

  // Requirements ------------------------------------------------------------------------------

  getJson('data/models.json')
    .then(function (data) {
      var table = byId('models-table');
      var body = table.querySelector('tbody');
      (data.models || []).forEach(function (model) {
        var row = document.createElement('tr');
        row.append(text('td', model.label));
        row.append(text('td', gib(model.downloadBytes), 'num'));
        row.append(text('td', gib(model.recommendedMemoryBytes), 'num'));
        var standing = document.createElement('td');
        standing.append(text('span', model.standing === 'CERTIFIED' ? 'Certified' : 'Candidate',
          'badge ' + (model.standing === 'CERTIFIED' ? 'badge-active' : 'badge-pending')));
        row.append(standing);
        body.append(row);
      });
      table.hidden = false;
      if (data.mac) {
        byId('requirements-lede').textContent =
          data.mac.chip + ', with at least ' + gib(data.mac.minimumMemoryBytes) +
          ' of memory for the smallest model. Each model wants a different amount; setup suggests the largest that fits, and you can add or remove models later in Settings → Models.';
      }
    })
    .catch(function () {});

  // First run ---------------------------------------------------------------------------------

  getJson('data/walkthrough.json')
    .then(function (data) {
      var list = byId('walkthrough-steps');
      guideGroups.setup = (data.steps || []).map(function (step) {
        return {
          title: step.title,
          body: step.body,
          alt: step.title,
          placeholder: 'First run screenshot',
          image: step.image || ('walkthrough/' + step.id + '.png')
        };
      });
      (data.steps || []).forEach(function (step, index) {
        var item = document.createElement('li');
        item.className = 'card step';
        item.id = 'step-' + step.id;

        var open = document.createElement('button');
        open.type = 'button';
        open.className = 'walkthrough-shot-open';
        open.setAttribute('aria-label', 'Enlarge first-run step ' + (index + 1) + ': ' + step.title);

        // Keep the truthful placeholder until a lived screenshot actually loads.
        var shot = text('div', 'Screenshot to come', 'shot');
        var image = new Image();
        image.alt = step.title;
        image.addEventListener('load', function () {
          shot.textContent = '';
          shot.append(image);
        });
        image.addEventListener('error', function () {
          guideGroups.setup[index].image = null;
        });
        image.src = step.image || ('walkthrough/' + step.id + '.png');
        open.append(shot);
        open.addEventListener('click', function () { openGuide('setup', index, open); });

        item.append(open, text('h3', step.title, 'h3'), text('p', step.body, 'card-body'), text('p', step.unchanged, 'unchanged'));
        list.append(item);
      });
      var links = byId('walkthrough-links');
      links.textContent = '';
      links.append(document.createTextNode('The steps are described in '));
      var journey = text('a', 'SETUP-JOURNEY.md');
      journey.href = 'https://github.com/' + Repository + '/blob/main/' + data.source;
      links.append(journey, document.createTextNode('; the workspace screen lens for VexBoard is '));
      var lens = text('a', 'vexlife-prod.screen-lens.json');
      lens.href = 'https://github.com/' + Repository + '/blob/main/' + data.screenLens;
      links.append(lens, document.createTextNode('.'));
    })
    .catch(function () {});
})();
