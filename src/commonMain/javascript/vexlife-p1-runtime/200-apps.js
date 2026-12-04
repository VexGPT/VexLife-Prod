//! Owner: Workspace apps + source templates
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // The left pane shows one app at a time. Choosing an app is presentation state only.
  const inSourceTemplate = (pageUrl) =>
    Boolean(pageUrl) && apps.sourceTemplateScopes.some((scope) => String(pageUrl).startsWith(scope));

  const renderApp = () => {
    const app = state.app;
    ui.appSelector.value = app;
    ui.archives.hidden = app !== apps.archives;
    ui.vexContext.hidden = app !== apps.vexContext;
    ui.viewport.hidden = app === apps.archives || app === apps.vexContext;
    ui.addressForm.dataset.app = app;
    ui.query.disabled = app === apps.archives || app === apps.vexContext;
    if (app === apps.archives || app === apps.vexContext) ui.frameStatus.hidden = true;
    root.dataset.vexApp = app;
    if (app === apps.archives) renderArchives();
    if (app === apps.vexContext) renderVexContext();
  };

