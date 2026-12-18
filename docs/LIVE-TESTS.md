# Testing the local Author demo

Use a local WKND SDK Author on port 4502, Ollama with llama3.2 installed, Chrome, Java 21 and Node 22 or newer.
These checks make local review and version records. Run them on a development instance.

Start the agent from the repository root.

```sh
cd agent-java
SERVER_ADDRESS=127.0.0.1 AI_ENABLED=true AEM_AGENT_LLM_PROVIDER=ollama \
  AEM_AGENT_LLM_OLLAMA_MODEL=llama3.2 AEM_ENABLED=true JEV_ENABLED=false \
  AEM_AUTHOR_URL=http://localhost:4502 AEM_DAM_ROOT=/content/dam/wknd-shared \
  mvn spring-boot:run
```

In another terminal, install workspace dependencies and serve the standalone build.

```sh
npm ci
cd client
npm run build:app
npm run preview -- --mode app --port 5173 --strictPort
```

Open [the assistant](http://localhost:5173/). The generation label distinguishes model output from a template fallback. The sample asset library, SEO estimates and simulated approval in the streaming demo are illustrative. The separate review panel uses the Java review service.

## WKND campaign walkthrough

1. Open [Campaign studio](http://localhost:5173/?campaign=1). Select a cover from WKND DAM and generate the starter hiking brief. The campaign requires a live model and connected Author.
2. Edit each section using its A2UI form. Check the copy, image and destination. The studio preview illustrates the layout. The WKND template controls the actual page.
3. Run **Check brand & assets**. The agent loads the `wknd` brand profile when present. Otherwise the **WKND demo** rules block “guaranteed”, “risk-free”, “number one” and “best ever”. These examples are illustrative. Editing a section clears the result.
4. **Create draft & submit for review** checks the inputs again, creates a unique child page and verifies its teasers and actions. Use **View rendered page** to inspect the unpublished result in Author. Sign in locally if prompted.
5. Approve, reject or request changes in the app. The WKND editor is a demo reviewer. No email, AEM workflow or activation is triggered. The timer starts at Generate and includes editing through review submission. Enter a measured manual duration for comparison. A single run is not a productivity study.

The extension uses `AI_CLIENT_URL` for the client. Build the client with `VITE_UE_PANEL_ORIGIN` set to the exact panel origin (default `http://localhost:9080`). The embedded client offers **Use editor page** when its parent sends a valid WKND page path. This choice changes the parent for a new draft. The browser test uses a local panel fixture on port 9080. It does not authenticate to Adobe.

## Browser checks

Run from the repository root in a third terminal.

```sh
cd client
npm run test:live
```

This exercises the wizard, two sequential page sections, live generation, editing, version read-back, governance, personalization, localization, schema and DAM queries, export downloads and approval. The model test fails if the backend switches to a template.

To include temporary writes to the local WKND and DAM repositories, use the following command. Set AEM_TEST_AUTH to the local username and password separated by a colon if the SDK uses non-default credentials.

```sh
A2UI_TEST_DRAFT=1 npm run test:live
```

- The teaser test creates a new **a2ui-** page under **/content/wknd/us/en**. It checks the editor URL, title, description and CTA in the Author response. It intercepts workflow submission and returns a test error to verify that a failed submission does not show a running workflow.
- The DAM test creates a uniquely named **a2ui-test-** asset under **/content/dam/aem-demo/generated**. It checks the master fields, changes the description and reads it back. This verifies repository data only. GraphQL delivery requires the matching content fragment model.
- The campaign test uses the default WKND demo rules, checks a blocked phrase, verifies the rendered teaser order, images, DAM references and links, and approves the app review. Use a development profile with those rules.
- All three write tests check the saved title before removing their own temporary records and verifying a 404. If interrupted, inspect the agent log for the unique test paths before manual cleanup.

No test activates content, sends a real workflow, deploys the Universal Editor extension or verifies public delivery. The local draft endpoint uses WKND's landing page template and teaser resource type. Code packages and external image uploads are outside this operation.
