//! Owner: Speech output (system voices + local Kokoro)
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // Speech: the Vextreme Spiral FAB's Read Aloud, ported and extended. When Speech is on, Vex
  // is read aloud as it streams, and its thoughts too if the person chooses. It reads the
  // Conversation/raw stream projections, never the DOM. The visual process projection is
  // a sibling observer of that same stream: freezing/reordering visual containers must
  // never become Speech input, drop speech deltas, or feed execution back upstream.
  // Kokoro voices run on this machine after a one-time model download; system voices are
  // limited to those that run on this machine. Either way the words are never sent to a
  // speech service.
  const SPEECH_SETTINGS = 'vexlife-prod.presentation.speech/v1';
  const KOKORO_MODULE_URL = 'https://cdn.jsdelivr.net/npm/kokoro-js@1.2.1/+esm';
  const KOKORO_MODEL_ID = 'onnx-community/Kokoro-82M-v1.0-ONNX';
  const KOKORO_VOICES = [
    { id: 'af_heart', name: 'Heart' },
    { id: 'af_bella', name: 'Bella' },
    { id: 'af_nicole', name: 'Nicole' },
    { id: 'bf_emma', name: 'Emma (UK)' },
    { id: 'am_michael', name: 'Michael' },
    { id: 'am_fenrir', name: 'Fenrir' },
    { id: 'am_puck', name: 'Puck' },
    { id: 'bm_george', name: 'George (UK)' }
  ];
  const speech = {
    systemSupported: 'speechSynthesis' in window && 'SpeechSynthesisUtterance' in window,
    open: false,
    choosing: false,
    queue: [],
    current: null,
    paused: false,
    generation: 0,
    stream: { reply: 0, thought: 0 },
    kokoro: { worker: null, state: 'idle', jobs: new Map(), nextId: 1, cache: new Map(), context: null, source: null },
    settings: { enabled: false, voice: 'kokoro:af_heart', readThoughts: false, rate: 1 }
  };

  const loadSpeechSettings = () => {
    try {
      const saved = JSON.parse(localStorage.getItem(SPEECH_SETTINGS) || '{}');
      speech.settings.enabled = saved.enabled === true;
      speech.settings.readThoughts = saved.readThoughts === true;
      if (typeof saved.voice === 'string' && saved.voice) speech.settings.voice = saved.voice;
      const rate = Number(saved.rate);
      if (Number.isFinite(rate)) speech.settings.rate = Math.min(1.6, Math.max(0.7, rate));
    } catch {}
  };

  const saveSpeechSettings = () => {
    try {
      localStorage.setItem(SPEECH_SETTINGS, JSON.stringify(speech.settings));
    } catch {}
  };

  const speechLanguage = () =>
    String(state.settings?.replyLanguage ?? document.documentElement.lang ?? 'en');

  const speechVoicePrefixes = () => {
    const language = speechLanguage();
    if (language === 'zh-Hans') return ['zh-cn', 'zh-sg', 'zh-hans', 'zh'];
    if (language === 'zh-Hant') return ['zh-tw', 'zh-hk', 'zh-mo', 'zh-hant', 'zh'];
    const normalized = language.toLowerCase();
    return [normalized, normalized.slice(0, 2)];
  };

  const localVoices = () => {
    if (!speech.systemSupported) return [];
    const prefixes = speechVoicePrefixes();
    const candidates = window.speechSynthesis.getVoices()
      .filter((voice) => voice.localService)
      .map((voice) => {
        const language = String(voice.lang || '').toLowerCase();
        const preference = prefixes.findIndex((prefix) => language.startsWith(prefix));
        return { voice, preference };
      })
      .filter((entry) => entry.preference >= 0);
    const bestPreference = Math.min(...candidates.map((entry) => entry.preference));
    return Number.isFinite(bestPreference)
      ? candidates
          .filter((entry) => entry.preference === bestPreference)
          .map((entry) => entry.voice)
      : [];
  };

  // Kokoro voices are English; other languages use this machine's own voices.
  const voiceChoices = () => {
    const natural = speechLanguage() === 'en'
      ? KOKORO_VOICES.map((voice) => ({ value: 'kokoro:' + voice.id, label: voice.name, group: 'natural' }))
      : [];
    const system = localVoices().map((voice) => ({ value: 'system:' + voice.voiceURI, label: voice.name, group: 'system' }));
    return natural.concat(system);
  };

  const chosenVoice = () => {
    const choices = voiceChoices();
    return choices.find((choice) => choice.value === speech.settings.voice) ?? choices[0] ?? null;
  };

  const speechText = (text) => String(text ?? '')
    .replace(/[*_#>~|]+/gu, ' ')
    .replace(/\[([^\]]+)\]\([^)]*\)/gu, (match, label) => label)
    .replace(/\s+/gu, ' ')
    .trim();

  const speechChunks = (text) => {
    const sentences = String(text).match(/[^.!?]+[.!?]*\s*/gu) || [];
    const chunks = [];
    let current = '';
    for (const sentence of sentences) {
      if (current && (current + sentence).length > 300) {
        chunks.push(current.trim());
        current = '';
      }
      current += sentence;
    }
    if (current.trim()) chunks.push(current.trim());
    return chunks;
  };

  // Runs inside a module Worker so the page stays responsive while Kokoro loads and speaks.
  function kokoroWorkerMain(moduleUrl, modelId) {
    let engine = null;
    let preparing = null;
    let generation = 0;
    let active = false;
    const queue = [];
    const options = async () => {
      try {
        if (self.navigator && self.navigator.gpu) {
          const adapter = await self.navigator.gpu.requestAdapter();
          if (adapter) return { device: 'webgpu', dtype: 'fp32' };
        }
      } catch (error) {}
      return { device: 'wasm', dtype: 'q8' };
    };
    const ready = () => {
      if (engine) return Promise.resolve(engine);
      if (preparing) return preparing;
      self.postMessage({ type: 'preparing' });
      preparing = import(moduleUrl).then(async (module) => {
        const chosen = await options();
        try {
          engine = await module.KokoroTTS.from_pretrained(modelId, chosen);
        } catch (error) {
          if (chosen.device !== 'webgpu') throw error;
          engine = await module.KokoroTTS.from_pretrained(modelId, { device: 'wasm', dtype: 'q8' });
        }
        self.postMessage({ type: 'ready' });
        return engine;
      }).catch((error) => {
        preparing = null;
        throw error;
      });
      return preparing;
    };
    const drain = async () => {
      if (active) return;
      active = true;
      try {
        while (queue.length) {
          const job = queue.shift();
          if (job.generation !== generation) continue;
          try {
            const tts = await ready();
            if (job.generation !== generation) continue;
            const raw = await tts.generate(job.text, { voice: job.voice, speed: 1 });
            const samples = raw && raw.audio;
            if (!samples || !samples.length) throw new Error('KOKORO_AUDIO_EMPTY');
            self.postMessage({ type: 'audio', id: job.id, sampleRate: raw.sampling_rate, samples: samples.buffer }, [samples.buffer]);
          } catch (error) {
            self.postMessage({ type: 'error', id: job.id, message: String((error && error.message) || error) });
          }
        }
      } finally {
        active = false;
      }
    };
    self.onmessage = (event) => {
      const value = event.data || {};
      if (value.type === 'cancel') {
        generation = value.generation;
        queue.length = 0;
        return;
      }
      if (value.type === 'prepare') {
        ready().catch((error) => self.postMessage({ type: 'error', id: null, message: String((error && error.message) || error) }));
        return;
      }
      if (value.type === 'generate') {
        generation = value.generation;
        queue.push(value);
        void drain();
      }
    };
  }

  const kokoroWorker = () => {
    const kokoro = speech.kokoro;
    if (kokoro.worker) return kokoro.worker;
    const source = '(' + kokoroWorkerMain.toString() + ')(' + JSON.stringify(KOKORO_MODULE_URL) + ', ' + JSON.stringify(KOKORO_MODEL_ID) + ');';
    const url = URL.createObjectURL(new Blob([source], { type: 'text/javascript' }));
    kokoro.worker = new Worker(url, { type: 'module' });
    kokoro.state = 'loading';
    kokoro.worker.onmessage = (event) => {
      const value = event.data || {};
      if (value.type === 'preparing' || value.type === 'ready') {
        kokoro.state = value.type === 'ready' ? 'ready' : 'loading';
        renderSpeech();
        return;
      }
      const job = kokoro.jobs.get(value.id);
      if (value.type === 'audio' && job) {
        kokoro.jobs.delete(value.id);
        job.resolve({ samples: new Float32Array(value.samples), sampleRate: value.sampleRate });
      } else if (value.type === 'error') {
        if (job) {
          kokoro.jobs.delete(value.id);
          job.reject(new Error(value.message));
        }
        if (kokoro.state !== 'ready') kokoro.state = 'failed';
        renderSpeech();
      }
    };
    kokoro.worker.onerror = () => {
      kokoro.state = 'failed';
      for (const job of kokoro.jobs.values()) job.reject(new Error('The natural voice stopped.'));
      kokoro.jobs.clear();
      renderSpeech();
    };
    return kokoro.worker;
  };

  const kokoroAudio = (text, voiceId) => {
    const kokoro = speech.kokoro;
    const key = voiceId + '|' + text;
    if (kokoro.cache.has(key)) return kokoro.cache.get(key);
    const id = kokoro.nextId++;
    const promise = new Promise((resolve, reject) => kokoro.jobs.set(id, { resolve, reject }));
    kokoroWorker().postMessage({ type: 'generate', id, text, voice: voiceId, generation: speech.generation });
    kokoro.cache.set(key, promise);
    if (kokoro.cache.size > 24) kokoro.cache.delete(kokoro.cache.keys().next().value);
    promise.catch(() => kokoro.cache.delete(key));
    return promise;
  };

  const audioContext = () => {
    const kokoro = speech.kokoro;
    if (!kokoro.context) {
      const Context = window.AudioContext || window.webkitAudioContext;
      if (!Context) return null;
      kokoro.context = new Context();
    }
    if (kokoro.context.state === 'suspended' && !speech.paused) kokoro.context.resume().catch(() => {});
    return kokoro.context;
  };

  const speakItem = (item, generation) => new Promise((resolve, reject) => {
    const voice = chosenVoice();
    if (!voice) {
      reject(new Error('No voice on this Mac can read aloud.'));
      return;
    }
    if (voice.value.startsWith('kokoro:')) {
      const voiceId = voice.value.slice('kokoro:'.length);
      const next = speech.queue[1];
      kokoroAudio(item.text, voiceId).then(({ samples, sampleRate }) => {
        if (generation !== speech.generation) {
          resolve();
          return;
        }
        const context = audioContext();
        if (!context) {
          reject(new Error('This browser cannot play the natural voice.'));
          return;
        }
        const buffer = context.createBuffer(1, samples.length, sampleRate);
        buffer.copyToChannel(samples, 0);
        const source = context.createBufferSource();
        source.buffer = buffer;
        source.playbackRate.value = speech.settings.rate;
        source.connect(context.destination);
        speech.kokoro.source = source;
        source.onended = () => {
          if (speech.kokoro.source === source) speech.kokoro.source = null;
          resolve();
        };
        source.start();
        if (next) kokoroAudio(next.text, voiceId).catch(() => {});
      }, reject);
      return;
    }
    const system = localVoices().find((candidate) => candidate.voiceURI === voice.value.slice('system:'.length));
    const utterance = new SpeechSynthesisUtterance(item.text);
    if (system) {
      utterance.voice = system;
      utterance.lang = system.lang;
    }
    utterance.rate = speech.settings.rate;
    utterance.onend = () => resolve();
    utterance.onerror = (event) => (event.error === 'interrupted' || event.error === 'canceled'
      ? resolve()
      : reject(new Error(String(event.error))));
    window.speechSynthesis.speak(utterance);
  });

  const pumpSpeech = () => {
    if (speech.current || speech.paused || !speech.queue.length) {
      renderSpeech();
      return;
    }
    const generation = speech.generation;
    speech.current = speech.queue[0];
    renderSpeech();
    speakItem(speech.current, generation).then(() => {
      if (generation !== speech.generation) return;
      speech.queue.shift();
      speech.current = null;
      pumpSpeech();
    }, () => {
      if (generation !== speech.generation) return;
      speech.current = null;
      const fallback = localVoices()[0];
      if (chosenVoice()?.group === 'natural' && fallback) {
        speech.settings.voice = 'system:' + fallback.voiceURI;
        saveSpeechSettings();
        renderSpeechVoices();
        notify(workspaceText('workspace.status.speech-natural-fallback'));
        pumpSpeech();
        return;
      }
      stopSpeech();
      notify(workspaceText('workspace.status.speech-stopped-unavailable'));
    });
  };

  const enqueueSpeech = (text, eventRef) => {
    for (const chunk of speechChunks(speechText(text))) speech.queue.push({ text: chunk, eventRef });
    pumpSpeech();
  };

  const stopSpeech = () => {
    speech.generation += 1;
    speech.queue = [];
    speech.current = null;
    speech.paused = false;
    speech.choosing = false;
    if (speech.systemSupported) window.speechSynthesis.cancel();
    const kokoro = speech.kokoro;
    if (kokoro.source) {
      try {
        kokoro.source.onended = null;
        kokoro.source.stop();
      } catch {}
      kokoro.source = null;
    }
    if (kokoro.context?.state === 'suspended') kokoro.context.resume().catch(() => {});
    if (kokoro.worker) kokoro.worker.postMessage({ type: 'cancel', generation: speech.generation });
    for (const job of kokoro.jobs.values()) job.reject(new Error('cancelled'));
    kokoro.jobs.clear();
    kokoro.cache.clear();
    renderSpeech();
  };

  const pauseOrResumeSpeech = () => {
    if (!speech.current && !speech.queue.length) {
      startReading(null);
      return;
    }
    speech.paused = !speech.paused;
    if (speech.systemSupported) {
      if (speech.paused) window.speechSynthesis.pause();
      else window.speechSynthesis.resume();
    }
    const context = speech.kokoro.context;
    if (context) {
      if (speech.paused) context.suspend().catch(() => {});
      else context.resume().catch(() => {});
    }
    if (!speech.paused) pumpSpeech();
    renderSpeech();
  };

  // Live speech follows the stream sentence by sentence; the tail is spoken on completion.
  const speakFresh = (text, offset, final) => {
    const pending = String(text ?? '').slice(offset);
    if (!pending.trim()) return offset + pending.length;
    const match = final ? null : pending.match(/^[\s\S]*[.!?:;](?=\s)|^[\s\S]*\n/u);
    const end = final ? pending.length : (match ? match[0].length : 0);
    if (end <= 0) return offset;
    enqueueSpeech(pending.slice(0, end), 'live');
    return offset + end;
  };

  const followStreamSpeech = (final) => {
    if (!speech.settings.enabled) return;
    if (speech.settings.readThoughts) {
      speech.stream.thought = speakFresh(state.streamedReasoning, speech.stream.thought, final || Boolean(state.streamedContent));
    }
    speech.stream.reply = speakFresh(state.streamedContent, speech.stream.reply, final);
  };

  const readablePlan = () => (isPrivate()
    ? (state.privateMode?.exchanges ?? []).flatMap((exchange, index) => [
        { role: 'human', content: exchange.human, eventRef: 'private.' + (index * 2 + 1) },
        { role: 'vex', content: exchange.vex, eventRef: 'private.' + (index * 2 + 2) }
      ])
    : (state.conversation?.messages ?? []))
    .filter((message) => String(message.content ?? '').trim())
    .map((message) => ({ eventRef: String(message.eventRef ?? ''), vex: message.role !== 'human', text: message.content }));

  const startReading = (eventRef) => {
    const plan = readablePlan();
    stopSpeech();
    if (!plan.length) {
      notify(workspaceText('workspace.status.speech-nothing-to-read'));
      return;
    }
    let index = eventRef ? plan.findIndex((message) => message.eventRef === eventRef) : -1;
    if (index < 0) {
      const vex = plan.map((message, at) => (message.vex ? at : -1)).filter((at) => at >= 0);
      index = vex.length ? vex[vex.length - 1] : plan.length - 1;
    }
    audioContext();
    for (const message of plan.slice(index)) enqueueSpeech(message.text, message.eventRef);
  };

  const stepReading = (direction) => {
    const plan = readablePlan();
    const at = plan.findIndex((message) => message.eventRef === speech.current?.eventRef);
    const target = plan[at + direction];
    if (at < 0 || !target) return;
    startReading(target.eventRef);
  };

  const markReading = () => {
    if (!ui.timeline) return;
    const current = speech.current?.eventRef;
    for (const item of ui.timeline.querySelectorAll('.message')) {
      item.classList.toggle('reading', Boolean(current) && current !== 'live' && item.dataset.eventRef === current);
    }
    ui.timeline.dataset.choosing = String(speech.choosing);
  };

  const renderSpeechVoices = () => {
    if (!ui.speechVoice) return;
    const choices = voiceChoices();
    const groups = [
      ['natural', workspaceText('workspace.label.speech-natural-voices')],
      ['system', workspaceText('workspace.label.speech-system-voices')]
    ].map(([group, label]) => {
      const members = choices.filter((choice) => choice.group === group);
      if (!members.length) return null;
      const node = document.createElement('optgroup');
      node.label = label;
      for (const choice of members) {
        const option = document.createElement('option');
        option.value = choice.value;
        option.textContent = choice.label;
        node.append(option);
      }
      return node;
    }).filter(Boolean);
    ui.speechVoice.replaceChildren(...groups);
    const chosen = chosenVoice();
    if (chosen) ui.speechVoice.value = chosen.value;
    ui.speechVoice.disabled = !choices.length;
  };

  const renderSpeech = () => {
    if (!ui.speech) return;
    ui.speech.hidden = !speech.open;
    ui.speech.dataset.open = String(speech.open);
    const playing = Boolean(speech.current) && !speech.paused;
    const busy = Boolean(speech.current) || speech.queue.length > 0;
    ui.speech.dataset.mode = playing ? 'playing' : busy ? 'paused' : 'idle';
    const action = ui.quickActions?.querySelector('.quick-action[data-action="speech"]');
    if (action) {
      action.setAttribute('aria-expanded', String(speech.open));
      action.setAttribute('aria-pressed', String(speech.settings.enabled));
      action.dataset.active = String(speech.settings.enabled);
    }
    ui.speechSwitch.setAttribute('aria-checked', String(speech.settings.enabled));
    ui.speechThoughts.checked = speech.settings.readThoughts;
    ui.speechRate.value = String(speech.settings.rate);
    ui.speechRateValue.textContent = speech.settings.rate.toFixed(1) + '×';
    const playPauseLabel =
      workspaceText(playing ? 'workspace.button.speech-pause' : 'workspace.button.speech-play');
    ui.speechPlay.setAttribute('aria-label', playPauseLabel);
    ui.speechPlay.title = playPauseLabel;
    ui.speechChoose.setAttribute('aria-pressed', String(speech.choosing));
    const usable = voiceChoices().length > 0;
    ui.speechSwitch.disabled = !usable;
    ui.speechPlay.disabled = !usable;
    ui.speechChoose.disabled = !usable;
    ui.speechStop.disabled = !busy;
    ui.speechPrevious.disabled = !busy || !speech.current || speech.current.eventRef === 'live';
    ui.speechNext.disabled = ui.speechPrevious.disabled;
    const natural = chosenVoice()?.group === 'natural';
    const kokoroState = speech.kokoro.state;
    ui.speechStatus.textContent = !usable
      ? workspaceText('workspace.status.speech-no-voice')
      : speech.choosing
        ? workspaceText('workspace.status.speech-choose-start')
        : natural && kokoroState === 'loading'
          ? workspaceText('workspace.status.speech-natural-loading')
          : natural && kokoroState === 'failed'
            ? workspaceText('workspace.status.speech-natural-failed')
            : busy
              ? workspaceText(playing ? 'workspace.status.speech-reading' : 'workspace.status.speech-paused')
              : speech.settings.enabled
                ? workspaceText(speech.settings.readThoughts
                    ? 'workspace.status.speech-thoughts-and-replies'
                    : 'workspace.status.speech-replies')
                : workspaceText('workspace.status.speech-off');
    markReading();
  };

