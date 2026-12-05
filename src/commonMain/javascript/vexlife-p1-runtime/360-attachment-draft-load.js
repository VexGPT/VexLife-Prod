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

;

