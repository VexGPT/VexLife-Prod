//! Owner: Initial loads + remaining observation cadence
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  void Promise.all([
    loadSourceCurrentness(),
    loadCurrentState(),
    loadConversationTurn(),
    loadAttachmentDraft(),
    loadLocalSources(),
    loadWorkspaceEffects(),
    loadWorkspaceChecks(),
    loadWorkspaceRuns(),
    loadConversationNavigation(),
    loadConversation(),
    loadVision()
  ])
    .then(() => {
      render();
      navigate(browser.initialPageUrl);
      renderApp();
      void loadContext().catch((error) => {
        state.context = null;
        renderSettings();
        renderVexContext();
        notify(
          error instanceof Error
            ? workspaceText('workspace.status.context-unavailable-detail')
                .replace('{detail}', String(error.message))
            : workspaceText('workspace.status.context-unavailable-build')
        );
      });
      void observeConversationTurn();
      void loadContextProfiles().catch(() => {});
      void loadVexLabs().catch((error) => {
        state.vexLabs = null;
        renderVexLabs();
        notify(error instanceof Error
          ? workspaceText('workspace.status.vex-labs-unavailable-detail')
              .replace('{detail}', String(error.message))
          : workspaceText('workspace.status.vex-labs-unavailable-build'));
      });
      void loadFoundationalField().catch(() => {});
      void loadPrivate().catch(() => {});
      void loadSettings().catch(() => {});
      void loadMemory().catch(() => {});
      void loadDiagnostics().catch(() => renderDiagnostics());
      void loadModels().catch(() => {});
      void loadPartnerConnectionAvailability().catch(() => {
        state.partnerConnectionAvailability = null;
        renderPartnerApiConnection();
      });
      // Release truth is outside Product startup truth. Observe it only after the core
      // presentation is already usable; its own freshness policy suppresses redundant
      // remote checks on later visibility opportunities.
      void loadReleaseAlerts().catch(() => {});
      // Observed: the presentation rendered with current service data.
      reportFact('PRESENTATION_ARRIVED', { presentation: 'workspace' });
    })
    .catch((error) => {
      setCompanionStatus('Unavailable', workspaceText('workspace.status.companion-unavailable'), '');
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.local-service-not-ready'));
    });

  setInterval(() => {
    void loadAttachmentDraft().catch(() => {});
    if (!state.pending) void loadConversation().catch(() => {});
    if (!state.visionInFlight) void loadVision().catch(() => {});
    if (!state.privateInFlight) void loadPrivate().catch(() => {});
    if (!state.conversationNavigationInFlight) {
      void loadConversationNavigation()
        .then((navigationObservation) => {
          if (
            navigationObservation.changedDimensions.includes('selection') &&
            state.conversationNavigation?.state === 'CURRENT' &&
            !state.pending &&
            !state.sendInFlight &&
            !state.conversationTurn?.display?.active
          ) {
            return refreshSelectedConversation();
          }
          return null;
        })
        .catch(() => {});
    }
  }, 2500);
})();
