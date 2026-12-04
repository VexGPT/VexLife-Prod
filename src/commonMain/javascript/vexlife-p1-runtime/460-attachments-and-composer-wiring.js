//! Owner: Attachment Draft + composer wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const applyAttachmentControl = async (controlRef, draftRef) => {
    if (!controlRef || !draftRef || state.sendInFlight || state.pending) return;
    try {
      const response = await effectFetch(service.attachmentControlPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ controlRef, draftRef })
      });
      const result = await readJson(response);
      state.attachmentDraft = result.draft ?? state.attachmentDraft;
      if (
        result.outcome === attachmentDraft.controlOutcome.realized &&
        controlRef === attachmentDraft.control.cancelStage
      ) {
        state.attachmentUploads.get(draftRef)?.xhr?.abort();
      }
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.attachment-refused'));
    } finally {
      renderComposer();
      if (controlRef === attachmentDraft.control.cancelStage) {
        window.setTimeout(() => {
          void loadAttachmentDraft().catch(() => {});
        }, 75);
      }
    }
  };

  const stageAttachmentFile = (file) => {
    if (!file || state.sendInFlight || state.pending) return;
    const draftRef = 'draft.attachment.' + crypto.randomUUID().toLowerCase();
    const xhr = new XMLHttpRequest();
    const upload = {
      draftRef,
      name: String(file.name || 'file'),
      loaded: 0,
      total: Number(file.size) || 0,
      xhr
    };
    state.attachmentUploads.set(draftRef, upload);
    renderComposer();

    xhr.open('POST', service.attachmentStagePath);
    xhr.responseType = 'json';
    xhr.setRequestHeader('accept', 'application/json');
    xhr.setRequestHeader('content-type', 'application/octet-stream');
    xhr.setRequestHeader(service.attachmentDraftRefHeader, draftRef);
    xhr.setRequestHeader(service.attachmentNameHeader, encodeURIComponent(upload.name));
    if (service.presentationSourceSha) {
      xhr.setRequestHeader(service.presentationSourceHeader, service.presentationSourceSha);
    }
    xhr.upload.addEventListener('progress', (event) => {
      upload.loaded = Number(event.loaded) || upload.loaded;
      upload.total = Number(event.total) || upload.total;
      renderComposer();
    });
    const settle = () => {
      state.attachmentUploads.delete(draftRef);
      renderComposer();
    };
    xhr.addEventListener('load', () => {
      try {
        const result =
          xhr.response && typeof xhr.response === 'object'
            ? xhr.response
            : null;
        if (xhr.status === 409 && result?.code === service.stalePresentationCode) {
          notify(
            String(result?.message ?? workspaceText('workspace.status.product-updated')) +
              ' ' + workspaceText('workspace.status.product-reloading')
          );
          window.setTimeout(() => window.location.reload(), 2500);
        }
        if (xhr.status >= 200 && xhr.status < 300 && result?.draft) {
          state.attachmentDraft = result.draft;
          if (result.outcome === attachmentDraft.stageOutcome.held && result.message) {
            notify(resolveText(result.message));
          }
        } else {
          notify(
            result?.message
              ? resolveText(result.message)
              : workspaceText('workspace.status.attachment-refused')
          );
        }
      } catch {
        notify(workspaceText('workspace.status.attachment-refused'));
      } finally {
        settle();
        void loadAttachmentDraft().catch(() => {});
      }
    });
    xhr.addEventListener('error', () => {
      settle();
      notify(workspaceText('workspace.status.attachment-refused'));
      void loadAttachmentDraft().catch(() => {});
    });
    xhr.addEventListener('abort', () => {
      settle();
      void loadAttachmentDraft().catch(() => {});
    });
    xhr.send(file);
    window.setTimeout(() => {
      void loadAttachmentDraft().catch(() => {});
    }, 100);
  };

  const stageAttachmentFiles = (files) => {
    const selected = Array.from(files ?? []);
    if (!selected.length) return;
    const currentCount = Number(state.attachmentDraft?.items?.length ?? 0);
    const room = Math.max(
      0,
      {{kotlin:vexlife.artifact.VexLifeLocalArtifact.MaximumPerRequest}} -
        currentCount -
        state.attachmentUploads.size
    );
    if (room <= 0) {
      notify(workspaceText('workspace.status.attachment-limit'));
      return;
    }
    selected.slice(0, room).forEach(stageAttachmentFile);
    if (selected.length > room) notify(workspaceText('workspace.status.attachment-limit'));
  };

  ui.attach?.addEventListener('click', () => {
    if (state.attachmentDraft?.display?.addControlRef !== attachmentDraft.control.add) return;
    ui.attachInput?.click();
  });
  ui.attachInput?.addEventListener('change', () => {
    const files = Array.from(ui.attachInput.files ?? []);
    ui.attachInput.value = '';
    stageAttachmentFiles(files);
  });
  ui.composerAttachments?.addEventListener('click', (event) => {
    const button = event.target.closest('button[data-control-ref][data-draft-ref]');
    if (!button) return;
    void applyAttachmentControl(
      String(button.dataset.controlRef ?? ''),
      String(button.dataset.draftRef ?? '')
    );
  });
  ui.draft.addEventListener('paste', (event) => {
    const files = Array.from(event.clipboardData?.files ?? []);
    if (!files.length || activeConversationController().kind !== 'canonical') return;
    event.preventDefault();
    stageAttachmentFiles(files);
  });
  ui.composeForm.addEventListener('dragover', (event) => {
    if (activeConversationController().kind === 'canonical' && !state.pending) {
      event.preventDefault();
    }
  });
  ui.composeForm.addEventListener('drop', (event) => {
    const files = Array.from(event.dataTransfer?.files ?? []);
    if (!files.length || activeConversationController().kind !== 'canonical' || state.pending) return;
    event.preventDefault();
    stageAttachmentFiles(files);
  });

  ui.composeForm.addEventListener('submit', (event) => {
    event.preventDefault();
    if (dictation.desiredActive) {
      void applyVoiceInputControl({
        controlRef: voiceInput.control.stop,
        abort: true
      });
    }
    submitActiveConversation();
  });

  ui.draft.addEventListener('keydown', (event) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
      event.preventDefault();
      if (dictation.desiredActive) {
        void applyVoiceInputControl({
          controlRef: voiceInput.control.stop,
          abort: true
        });
      }
      submitActiveConversation();
    }
  });

  ui.draft.addEventListener('input', () => {
    if (dictation.desiredActive) {
      void applyVoiceInputControl({
        controlRef: voiceInput.control.stop,
        abort: true
      });
    }
    sizeDraft();
  });
