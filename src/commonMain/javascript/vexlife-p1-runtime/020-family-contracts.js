//! Owner: Family contract projections: partner providers, apps, browser, Conversation Turn, Attachment Draft, Local Sources, Workspace Effects/Checks/Runs, Voice Input
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const partnerProviders = Object.freeze({{slot:partnerProviders}});
  const apps = Object.freeze({
    keys: {{slot:workspaceApps}},
    sourceTemplate: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceApp.SourceTemplate.key)}},
    archives: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceApp.Archives.key)}},
    vexContext: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceApp.VexContext.key)}},
    browser: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceApp.Browser.key)}},
    sourceTemplateScopes: {{slot:sourceTemplateScopes}},
    sourceTemplateHome: {{slot:sourceTemplateHome}},
    storageKey: 'vexlife-prod.presentation.app'
  });
  const browser = Object.freeze({
    initialPageUrl: {{kotlin:jsString(vexlife.browser.VexLifeProdBrowserContract.InitialPageUrl)}},
    humanPageSchemes: {{slot:humanPageSchemes}},
    rejectedHumanPageHosts: {{slot:rejectedHumanPageHosts}},
    rejectedHumanPageHostSuffix: {{kotlin:jsString(vexlife.browser.VexLifeProdBrowserContract.RejectedHumanPageHostSuffix)}},
    admittedHosts: {{slot:admittedHosts}},
    frameHostSuffix: {{kotlin:jsString(vexlife.browser.VexLifeProdBrowserContract.FrameHostSuffix)}},
    frameHostPort: {{kotlin:vexlife.browser.VexLifeProdBrowserContract.FrameHostPort}},
    contextCharacterLimit: {{kotlin:vexlife.browser.VexLifeProdBrowserContract.ContextCharacterLimit}},
    maxTitleCharacters: {{kotlin:vexlife.browser.VexLifeProdBrowserContract.MaxTitleCharacters}},
    captureRendered: {{kotlin:jsString(vexlife.browser.VexLifeProdBrowserContract.CaptureRendered)}},
    messageType: 'vexlife.browser-context/v1',
    authoredBrowserShare: {{slot:authoredBrowserShare}}
  });
  // Kotlin ConversationTurn Family vocabulary crossing into presentation. The current
  // State/DisplayState itself is observed from the service, not invented in JavaScript.
  const conversationTurn = Object.freeze({
    control: Object.freeze({
      send: {{kotlin:jsString(vexlife.conversation.VexLifeConversationTurnFamily.ControlSend)}},
      stop: {{kotlin:jsString(vexlife.conversation.VexLifeConversationTurnFamily.ControlStop)}}
    }),
    outcome: Object.freeze({
      realized: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.ConversationControlOutcome.REALIZED.name)}}
    })
  });
  // Kotlin Attachment Draft Family vocabulary. State/DisplayState arrive from the
  // service; the browser only realizes the native file picker/upload and invokes
  // exact Controls projected by that Family.
  const attachmentDraft = Object.freeze({
    state: Object.freeze({
      empty: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.StateEmpty)}},
      draft: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.StateDraft)}}
    }),
    status: Object.freeze({
      staging: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.ItemStatus.STAGING.name)}},
      ready: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.ItemStatus.READY.name)}},
      held: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.ItemStatus.HELD.name)}}
    }),
    control: Object.freeze({
      add: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.ControlAddFiles)}},
      cancelStage: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.ControlCancelStage)}},
      remove: {{kotlin:jsString(vexlife.attachment.VexLifeAttachmentDraftFamily.ControlRemove)}}
    }),
    stageOutcome: Object.freeze({
      ready: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.AttachmentStageOutcome.READY.name)}},
      held: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.AttachmentStageOutcome.HELD.name)}},
      cancelled: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.AttachmentStageOutcome.CANCELLED.name)}}
    }),
    controlOutcome: Object.freeze({
      realized: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.AttachmentControlOutcome.REALIZED.name)}}
    })
  });
  // Kotlin Local Sources Family vocabulary. The browser projects State/DisplayState
  // and invokes exact Controls; host folder selection and grant admission stay in the service.
  const localSources = Object.freeze({
    control: Object.freeze({
      add: {{kotlin:jsString(vexlife.sources.VexLifeLocalSourcesFamily.ControlAddFolder)}},
      remove: {{kotlin:jsString(vexlife.sources.VexLifeLocalSourcesFamily.ControlRemove)}}
    }),
    outcome: Object.freeze({
      realized: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.LocalSourcesControlOutcome.REALIZED.name)}},
      cancelled: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.LocalSourcesControlOutcome.CANCELLED.name)}},
      unavailable: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.LocalSourcesControlOutcome.UNAVAILABLE.name)}},
      refused: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.LocalSourcesControlOutcome.REFUSED.name)}},
      notLawfulNow: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.LocalSourcesControlOutcome.NOT_LAWFUL_NOW.name)}}
    })
  });
  // Stronger human authority remains separate from the Local Source read grant.
  const workspaceEffects = Object.freeze({
    control: Object.freeze({
      allow: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceEffectsFamily.ControlAllow)}},
      revoke: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceEffectsFamily.ControlRevoke)}}
    }),
    outcome: Object.freeze({
      realized: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REALIZED.name)}},
      refused: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REFUSED.name)}},
      notLawfulNow: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.NOT_LAWFUL_NOW.name)}}
    }),
    allowRef: {{kotlin:jsString(VexLifeWebP1.LocalSourceAllowChanges.identity.ref)}},
    revokeRef: {{kotlin:jsString(VexLifeWebP1.LocalSourceStopChanges.identity.ref)}}
  });
  const workspaceChecks = Object.freeze({
    control: Object.freeze({
      allow: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceChecksFamily.ControlAllow)}},
      revoke: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceChecksFamily.ControlRevoke)}}
    }),
    outcome: Object.freeze({
      realized: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REALIZED.name)}},
      refused: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REFUSED.name)}},
      notLawfulNow: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceChecksControlOutcome.NOT_LAWFUL_NOW.name)}}
    }),
    allowRef: {{kotlin:jsString(VexLifeWebP1.LocalSourceAllowChecks.identity.ref)}},
    revokeRef: {{kotlin:jsString(VexLifeWebP1.LocalSourceStopChecks.identity.ref)}}
  });
  const workspaceRuns = Object.freeze({
    control: Object.freeze({
      allow: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceRunsFamily.ControlAllow)}},
      revoke: {{kotlin:jsString(vexlife.workspace.VexLifeWorkspaceRunsFamily.ControlRevoke)}}
    }),
    outcome: Object.freeze({
      realized: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REALIZED.name)}},
      refused: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REFUSED.name)}},
      notLawfulNow: {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.WorkspaceRunsControlOutcome.NOT_LAWFUL_NOW.name)}}
    }),
    allowRef: {{kotlin:jsString(VexLifeWebP1.LocalSourceAllowTests.identity.ref)}},
    revokeRef: {{kotlin:jsString(VexLifeWebP1.LocalSourceStopTests.identity.ref)}}
  });
  // Serialization boundary for the Kotlin VoiceInput Family. Browser code realizes
  // Effects but does not invent Product State, Control, reason refs or display keys.
  const voiceInput = Object.freeze({
    state: Object.freeze({
      ready: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.StateReady)}},
      requestingMicrophone: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.StateRequestingMicrophone)}},
      listening: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.StateListening)}},
      stopping: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.StateStopping)}},
      held: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.StateHeld)}},
      failed: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.StateFailed)}}
    }),
    control: Object.freeze({
      start: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.ControlStart)}},
      stop: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.ControlStop)}}
    }),
    effect: Object.freeze({
      beginLocalDictation: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.EffectBeginLocalDictation)}},
      endLocalDictation: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.EffectEndLocalDictation)}}
    }),
    holdReason: Object.freeze({
      localRecognitionUnavailable: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.HoldReason.LocalRecognitionUnavailable.reasonRef)}},
      microphoneApiUnavailable: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.HoldReason.MicrophoneApiUnavailable.reasonRef)}},
      audioFeedbackUnavailable: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.HoldReason.AudioFeedbackUnavailable.reasonRef)}}
    }),
    failureReason: Object.freeze({
      microphonePermissionRequired: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.FailureReason.MicrophonePermissionRequired.reasonRef)}},
      microphoneUnavailable: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.FailureReason.MicrophoneUnavailable.reasonRef)}},
      recognitionStopped: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.FailureReason.RecognitionStopped.reasonRef)}},
      unknown: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.FailureReason.Unknown.reasonRef)}}
    }),
    attentionOverlay: {{kotlin:jsString(vexlife.voiceinput.VexLifeVoiceInputFamily.Attention.Overlay.name)}},
    displayByState: Object.freeze({{slot:voiceStateDisplays}}),
    holdDisplayByReason: Object.freeze({{slot:voiceHoldDisplays}}),
    failureDisplayByReason: Object.freeze({{slot:voiceFailureDisplays}}),
    actByState: Object.freeze({{slot:voiceActByState}}),
    capabilityStateByFacts: Object.freeze({{slot:voiceCapabilityStateByFacts}}),
    failureStateByReason: Object.freeze({{slot:voiceFailureStateByReason}}),
    recognitionStartedState: {{slot:voiceRecognitionStartedState}}
  });

