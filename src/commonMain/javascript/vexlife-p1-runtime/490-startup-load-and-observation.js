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
      void observeConversationChanges();
      void observeConversationNavigationEvents();
      void observeAttachmentDraft();
      void observePrivate();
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
      void observeModels();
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

  // Vision still crosses a native/OS boundary whose push relationship is not yet
  // established. Keep only that held observation here until its source boundary is proven.
  setInterval(() => {
    if (!state.visionInFlight) void loadVision().catch(() => {});
  }, 2500);
})();
