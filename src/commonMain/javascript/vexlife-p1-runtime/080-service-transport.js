//! Owner: Local Product service transport (fetch, event stream, notify)
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const readJson = async (response) => {
    const value = await response.json();
    if (!response.ok) {
      const error = new Error(String(value?.message ?? ('HTTP ' + response.status)));
      error.vexStatus = response.status;
      error.vexResponse = value;
      throw error;
    }
    return value;
  };

  const productFetch = async (path, init = {}) => {
    const headers = new Headers(init.headers || {});
    if (service.presentationSourceSha) {
      headers.set(service.presentationSourceHeader, service.presentationSourceSha);
    }
    const response = await fetch(path, { ...init, headers });
    if (response.status === 409) {
      let value = null;
      try { value = await response.clone().json(); } catch {}
      if (value?.code === service.stalePresentationCode) {
        notify(String(value?.message ?? workspaceText('workspace.status.product-updated')) + ' ' + workspaceText('workspace.status.product-reloading'));
        window.setTimeout(() => window.location.reload(), 2500);
      }
    }
    return response;
  };

  const effectFetch = productFetch;

  const downloadProductArtifact = async (path, fallbackName) => {
    const response = await productFetch(path, {
      headers: { accept: 'application/octet-stream, application/json' },
      cache: 'no-store'
    });
    if (!response.ok) {
      return readJson(response);
    }

    const disposition = String(response.headers.get('content-disposition') ?? '');
    const filenameMatch =
      /filename="([^"]+)"/iu.exec(disposition) ??
      /filename=([^;]+)/iu.exec(disposition);
    const filename =
      String(filenameMatch?.[1] ?? fallbackName)
        .trim()
        .replace(/^"|"$/gu, '');
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || fallbackName;
    link.hidden = true;
    document.body.append(link);
    try {
      link.click();
    } finally {
      link.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 0);
    }
  };

  const readEventStream = async (response, onEvent) => {
    if (!response.ok) return readJson(response);
    if (!response.body) throw new Error(workspaceText('workspace.status.conversation-stream-body-unavailable'));
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';

    const consume = (raw) => {
      const data = raw
        .split(/\r?\n/gu)
        .filter((line) => line.startsWith('data:'))
        .map((line) => line.slice(5).trimStart())
        .join('\n');
      if (!data) return false;
      if (data === '[DONE]') return true;
      let event;
      try { event = JSON.parse(data); }
      catch { throw new Error(workspaceText('workspace.status.conversation-stream-invalid-json')); }
      return onEvent(event) === true;
    };

    try {
      for (;;) {
        const next = await reader.read();
        if (next.done) break;
        buffer += decoder.decode(next.value, { stream: true });
        for (;;) {
          const match = buffer.match(/\r?\n\r?\n/u);
          if (!match || match.index === undefined) break;
          const raw = buffer.slice(0, match.index);
          buffer = buffer.slice(match.index + match[0].length);
          if (consume(raw)) {
            try { await reader.cancel(); } catch {}
            return;
          }
        }
      }
      buffer += decoder.decode();
      if (buffer.trim() && consume(buffer)) {
        try { await reader.cancel(); } catch {}
      }
    } catch (error) {
      try { await reader.cancel(error); } catch {}
      throw error;
    }
  };

  const notify = (message) => {
    if (!ui.snackbar) return;
    ui.snackbar.textContent = message;
    ui.snackbar.hidden = false;
    clearTimeout(notify.timer);
    notify.timer = setTimeout(() => { ui.snackbar.hidden = true; }, 4800);
  };

