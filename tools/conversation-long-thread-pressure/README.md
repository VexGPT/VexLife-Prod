# Conversation long-thread lived pressure

`[VXG RealForever]`

Product-owned L6 host pressure for `docs/work/vexlife-convo-ux-refinement/README.md`.

This adapter exists because very deep Conversation behavior is a recurring browser/service proof
burden that source and unit tests cannot establish. It does **not** create another Conversation,
Memory, navigation, prompt, timeline or result owner.

~~~text
scratch canonical Home
-> 2048 completed turns in Conversation A + 128 in B
-> real VexLifeProdLocalService + generated VexWeb
-> deterministic streaming executor only for the external-model effect
-> installed Chromium-family engine over loopback
-> Selection / scroll / DOM residency / Jump Latest / Send / restart pressure
-> build/conversation-long-thread-pressure/result.json
~~~

Everything is synthetic and disposable. The adapter never points at the person's real Vex Home and
never calls a live model/provider. Kotlin lives under `src/jvmTest` and the dedicated Gradle task uses
the JVM test classpath, so none of the harness ships in Product.

Run on an Apple-silicon Mac with an installed Chromium-family browser:

~~~bash
node tools/conversation-long-thread-pressure/run.mjs \
  --result-dir build/conversation-long-thread-pressure
~~~

The source-owned runner binds the exact clean Git head/tree, locates a fixed admitted browser
candidate, applies the Product's bounded 4 GiB Gradle compilation profile, and invokes the
experiment-only `conversationLongThreadPressure` task. The Kotlin adapter owns its synthetic Home,
service lifetime, browser-process timeout and result formation. The browser observer owns only
presentation measurements/assertions.

Current pressure inputs are deliberately not release semantics:

~~~text
Conversation source page      32 completed turns
ordinary mounted neighborhood 128 messages
mounted shift                  64 messages
~~~

The result records actual service, browser, DOM, heap/layout/timing and restart evidence so those
values can be retained or changed from evidence rather than assumption.

For the PR767 Conversation-stability routes, `browser-full.json` also emits `experienceEdges[]`.
Each receipt carries the exact stable Experience Graph edge ref witnessed by the real browser/service
route. The ref is a backlink into the canonical graph/criteria; this pressure tool does not author a
second criteria source or promote source-link presence into runtime PASS.

Relay binding for the host leg:

~~~json
{
  "command": "node",
  "args": [
    "tools/conversation-long-thread-pressure/run.mjs",
    "--result-dir",
    "build/conversation-long-thread-pressure"
  ],
  "proofClass": "TEST",
  "mutationClass": "NONE"
}
~~~

Relay/VexLocalBridge owns carriage, attempt identity, timeouts outside this command and canonical
RETURN formation. Do not wrap this tool in another chat-authored package protocol.

<!-- [VXG RealForever][VEXLIFE-PROD][CONVERSATION][L6][LONG-THREAD-PRESSURE] -->