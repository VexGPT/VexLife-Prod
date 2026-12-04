//! Owner: Vex Labs (Context Profiles) draft helpers
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const vexLabsProfileBudgetFieldRef = 'field.vexlife-prod.context-profile.input-token-budget';
  const vexLabsMemoryBudgetFieldRef = 'field.vexlife-prod.continuity.maximum-memory-tokens';
  const isVexLabs = () => state.companionMode === 'LAB';
  const ensureVexLabsDraft = () => {
    if (state.vexLabsDraft) return state.vexLabsDraft;
    const defaults = state.vexLabs?.defaults;
    state.vexLabsDraft = {
      inputTokenBudget: Number(defaults?.inputTokenBudget ?? 192000),
      maximumMemoryTokens: Number(defaults?.maximumMemoryTokens ?? 100000),
      memoryMode: String(defaults?.memoryMode ?? 'CURRENT')
    };
    return state.vexLabsDraft;
  };

  const vexLabsDraftMatchesLastTest = () => {
    const draft = ensureVexLabsDraft();
    const tested = state.vexLabsLastResult;
    return Boolean(
      tested?.state === 'LAB_TURN_COMPLETED' &&
      Number(tested.promptInputTokenBudget) === Number(draft.inputTokenBudget) &&
      Number(tested.maximumMemoryTokens) === Number(draft.maximumMemoryTokens) &&
      String(tested.memoryMode) === String(draft.memoryMode)
    );
  };

  const vexLabsAdmissionText = (admission) => {
    if (!admission) return '';
    const requested = Number(admission.requestedInputTokenBudget ?? 0).toLocaleString();
    const minimum = Number(admission.minimumInputTokenBudget ?? 0).toLocaleString();
    const key =
      admission.reason === 'IMMEDIATE_PRIOR_REQUIRED'
        ? 'workspace.description.vex-labs-admission-immediate-prior'
        : 'workspace.description.vex-labs-admission-current-state';
    return workspaceText(key)
      .replace('{requested}', requested)
      .replace('{minimum}', minimum);
  };

