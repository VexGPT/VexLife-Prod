//! Owner: VexLifeAttachmentDraftFamily load
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const loadAttachmentDraft = async (renderNow = true) => {
    const observedSequence = attachmentDraftStreamSequence;
    const response = await productFetch(service.attachmentDraftPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    return applyAttachmentDraftSnapshot(
      await readJson(response),
      observedSequence,
      renderNow
    );
  };

  const observeAttachmentDraft = async () => {
    for (;;) {
      try {
        const response = await productFetch(service.attachmentDraftEventsPath, {
          headers: { accept: 'text/event-stream' },
          cache: 'no-store'
        });
        if (!response.ok) {
          await readJson(response);
          throw new Error(workspaceText('workspace.status.attachment-refused'));
        }
        await readEventStream(response, (projection) => {
          attachmentDraftStreamSequence += 1;
          applyAttachmentDraftProjection(projection);
          return false;
        });
      } catch {
        // Draft State is retained by the Product runtime. Reconnect this presentation
        // subscriber rather than periodically rediscovering the draft.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 250));
    }
  };

