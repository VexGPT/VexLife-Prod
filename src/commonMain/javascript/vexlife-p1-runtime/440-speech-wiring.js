//! Owner: Speech wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  loadSpeechSettings();
  if (speech.systemSupported) {
    window.speechSynthesis.addEventListener('voiceschanged', () => {
      renderSpeechVoices();
      renderSpeech();
    });
  }
  ui.speechSwitch.addEventListener('click', () => {
    speech.settings.enabled = !speech.settings.enabled;
    saveSpeechSettings();
    if (speech.settings.enabled) {
      audioContext();
      if (chosenVoice()?.group === 'natural') kokoroWorker().postMessage({ type: 'prepare' });
    } else {
      stopSpeech();
    }
    renderSpeech();
  });
  ui.speechVoice.addEventListener('change', () => {
    speech.settings.voice = ui.speechVoice.value;
    saveSpeechSettings();
    if (chosenVoice()?.group === 'natural') {
      audioContext();
      kokoroWorker().postMessage({ type: 'prepare' });
    }
    renderSpeech();
  });
  ui.speechThoughts.addEventListener('change', () => {
    speech.settings.readThoughts = ui.speechThoughts.checked;
    saveSpeechSettings();
    renderSpeech();
  });
  ui.speechRate.addEventListener('input', () => {
    speech.settings.rate = Math.min(1.6, Math.max(0.7, Number(ui.speechRate.value) || 1));
    saveSpeechSettings();
    if (speech.kokoro.source) speech.kokoro.source.playbackRate.value = speech.settings.rate;
    renderSpeech();
  });
  ui.speechPlay.addEventListener('click', pauseOrResumeSpeech);
  ui.speechStop.addEventListener('click', stopSpeech);
  ui.speechPrevious.addEventListener('click', () => stepReading(-1));
  ui.speechNext.addEventListener('click', () => stepReading(1));
  ui.speechChoose.addEventListener('click', () => {
    speech.choosing = !speech.choosing;
    renderSpeech();
  });
  ui.timeline.addEventListener('click', (event) => {
    if (!speech.choosing) return;
    const item = event.target.closest('.message');
    if (!item?.dataset.eventRef) return;
    event.preventDefault();
    startReading(item.dataset.eventRef);
  });
