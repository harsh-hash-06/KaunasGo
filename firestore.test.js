const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_kaunas_123";
const BOB_UID = "bob_kaunas_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write saved_places, favourite_routes, or profile", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saved_places").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_places").doc("home").set({
      userId: ALICE_UID,
      placeType: "HOME",
      name: "Home",
      address: "Laisves al. 1",
      latitude: 54.8985,
      longitude: 23.9036,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favourite_routes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").get());
});

test("Authenticated owner: valid saved_place create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const placeRef = aliceDb.collection("users").doc(ALICE_UID).collection("saved_places").doc("home_place");

  await assertSucceeds(
    placeRef.set({
      userId: ALICE_UID,
      placeType: "HOME",
      name: "My Home",
      address: "Laisves al. 50, Kaunas",
      latitude: 54.8985,
      longitude: 23.9036,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_places").get());

  await assertSucceeds(
    placeRef.update({
      name: "Home Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    placeRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_places").doc("bad_doc").set({
      id: "bad_doc",
      userId: ALICE_UID,
      placeType: "WORK",
      name: "Work",
      address: "KTU",
      latitude: 54.904,
      longitude: 23.957,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_places").doc("future_doc").set({
      userId: ALICE_UID,
      placeType: "WORK",
      name: "Future",
      address: "Kaunas",
      latitude: 54.9,
      longitude: 23.9,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  await assertSucceeds(placeRef.delete());
});

test("Authenticated owner: valid favourite_route and profile create & update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favourite_routes").doc("fav_1").set({
      userId: ALICE_UID,
      originName: "Laisves al.",
      originLat: 54.8985,
      originLon: 23.9036,
      destinationName: "Kauno pilis",
      destinationLat: 54.899,
      destinationLon: 23.885,
      routeSummary: "T13 • 14 min",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredLanguage: "en",
      defaultMapLayer: "NORMAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").update({
      preferredLanguage: "fr",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 5000);
    await ctx.firestore().collection("users").doc(BOB_UID).collection("saved_places").doc("bob_home").set({
      userId: BOB_UID,
      placeType: "HOME",
      name: "Bob Home",
      address: "Savanoriu pr.",
      latitude: 54.91,
      longitude: 23.93,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("saved_places").doc("bob_home").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("saved_places").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("saved_places").doc("bob_home").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
