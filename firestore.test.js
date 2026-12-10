const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_outsider_789";
const WORKSPACE_ID = "softtech_principal";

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

function buildWorkspace(uid, ts) {
  return {
    workspaceId: WORKSPACE_ID,
    companyName: "SOFT TECH",
    createdBy: uid,
    memberUids: [uid],
    lastSequence: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildProfile(uid, ts) {
  return {
    workspaceId: WORKSPACE_ID,
    updatedByUserId: uid,
    companyName: "SOFT TECH",
    tagline: "Soluções gráficas e design gráfico",
    taxId: "500123456",
    address: "Luanda, Angola",
    phone: "+244 945 971 149",
    email: "contacto@softtech.ao",
    website: "softtech.ao",
    currencyCode: "AOA",
    defaultTaxRatePercent: 14,
    defaultNotes: "Obrigado pela preferência.",
    ibanNumber: "AO06 0040 0000 7403 9662 1015 9",
    payPayEntity: "10116",
    payPayReference: "945971149",
    unitelEntity: "00930",
    unitelReference: "945971149",
    showBrandLogo: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildClient(uid, memberUids, ts) {
  return {
    workspaceId: WORKSPACE_ID,
    createdByUserId: uid,
    memberUids,
    name: "Cliente Angola Lda",
    taxId: "5401234567",
    email: "contas@cliente.ao",
    phone: "+244 923 000 111",
    address: "Talatona, Luanda",
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildDocument(uid, operatorName, memberUids, seq, docNumber, ts, overrides = {}) {
  return {
    workspaceId: WORKSPACE_ID,
    memberUids,
    issuedByUserId: uid,
    issuedByName: operatorName,
    docType: "FATURA",
    docNumber,
    sequenceNumber: seq,
    status: "PENDENTE",
    paymentMethod: "IBAN",
    paymentDetails: "IBAN: AO06 0040 0000 7403 9662 1015 9",
    currencyCode: "AOA",
    issuerName: "SOFT TECH",
    issuerTagline: "Soluções gráficas e design gráfico",
    issuerTaxId: "500123456",
    issuerAddress: "Luanda",
    issuerPhone: "+244 945 971 149",
    issuerEmail: "contacto@softtech.ao",
    clientId: "client_1",
    clientName: "Cliente Angola Lda",
    clientTaxId: "5401234567",
    clientEmail: "contas@cliente.ao",
    clientPhone: "+244 923 000 111",
    clientAddress: "Talatona, Luanda",
    items: [
      {
        description: "Impressão de Cartões",
        quantity: 2.0,
        unitPriceCents: 1500000,
        discountPercent: 0,
        taxRatePercent: 14,
        lineTotalCents: 3420000,
      },
    ],
    subtotalCents: 3000000,
    discountCents: 0,
    taxCents: 420000,
    totalCents: 3420000,
    issuedDateIso: "2026-12-10",
    dueDateIso: "2026-12-25",
    notes: "Pagamento por IBAN, PayPay AO ou Unitel Money.",
    integrityHash: "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90",
    verificationCode: "ST-A1B2-C3D4",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated users and non-members cannot access workspace data", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("workspaces").doc(WORKSPACE_ID).set(buildWorkspace(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("workspaces").doc(WORKSPACE_ID).collection("profile").doc("business").set(buildProfile(ALICE_UID, ts))
  );

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(
    unauthDb.collection("workspaces").doc(WORKSPACE_ID).collection("documents").where("memberUids", "array-contains", ALICE_UID).get()
  );

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(
    charlieDb.collection("workspaces").doc(WORKSPACE_ID).collection("profile").doc("business").get()
  );
  await assertFails(
    charlieDb.collection("workspaces").doc(WORKSPACE_ID).collection("documents").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Multiple logins share sequential counter without repeating invoice numbers and record operator name", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const wsRefAlice = aliceDb.collection("workspaces").doc(WORKSPACE_ID);
  const wsRefBob = bobDb.collection("workspaces").doc(WORKSPACE_ID);

  // 1. Alice initializes workspace
  await assertSucceeds(wsRefAlice.set(buildWorkspace(ALICE_UID, ts)));

  // 2. Alice increments counter to 1 and issues FT 2026/0001 as "Alice Silva"
  await assertSucceeds(wsRefAlice.update({ lastSequence: 1, updatedAt: new Date(Date.now() - 3000) }));
  await assertSucceeds(
    wsRefAlice
      .collection("documents")
      .doc("seq_1")
      .set(buildDocument(ALICE_UID, "Alice Silva", [ALICE_UID], 1, "FT 2026/0001", ts))
  );

  // 3. Bob joins the same workspace
  await assertSucceeds(
    wsRefBob.update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // 4. Bob cannot forge a duplicate/out-of-sync sequenceNumber (neither arbitrary doc ID nor existing seq_1!)
  await assertFails(
    wsRefBob
      .collection("documents")
      .doc("doc_dup")
      .set(buildDocument(BOB_UID, "Bob Mendes", [ALICE_UID, BOB_UID], 1, "FT 2026/0001", ts))
  );
  await assertFails(
    wsRefBob
      .collection("documents")
      .doc("seq_1")
      .set(buildDocument(BOB_UID, "Bob Mendes", [ALICE_UID, BOB_UID], 1, "FT 2026/0001", ts))
  );

  // 5. Bob increments counter strictly by +1 (to 2) and issues FT 2026/0002 as "Bob Mendes" with PayPay AO
  await assertSucceeds(wsRefBob.update({ lastSequence: 2, updatedAt: new Date(Date.now() - 1000) }));
  await assertSucceeds(
    wsRefBob
      .collection("documents")
      .doc("seq_2")
      .set(
        buildDocument(BOB_UID, "Bob Mendes", [ALICE_UID, BOB_UID], 2, "FT 2026/0002", ts, {
          paymentMethod: "PAYPAY_AO",
          paymentDetails: "PayPay AO • ENTIDADE: 10116 | REFERÊNCIA: 945971149",
        })
      )
  );

  // 6. Bob cannot spoof Alice's UID when issuing (increment to 3, then spoofing fails)
  await assertSucceeds(
    wsRefBob.update({ lastSequence: 3, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    wsRefBob
      .collection("documents")
      .doc("seq_3")
      .set(buildDocument(ALICE_UID, "Alice Silva", [ALICE_UID, BOB_UID], 3, "FT 2026/0003", ts))
  );

  // 7. Bob can list documents where memberUids contains Bob's UID
  await assertSucceeds(
    wsRefBob.collection("documents").where("memberUids", "array-contains", BOB_UID).get()
  );

  // 8. Atomic batch/transaction: Alice increments lastSequence to 4 AND creates seq_4 in one commit
  const batch = aliceDb.batch();
  batch.update(wsRefAlice, { lastSequence: 4, updatedAt: new Date(Date.now() - 200) });
  batch.set(
    wsRefAlice.collection("documents").doc("seq_4"),
    buildDocument(ALICE_UID, "Alice Silva", [ALICE_UID, BOB_UID], 4, "FT 2026/0004", ts)
  );
  await assertSucceeds(batch.commit());
});

test("Payment methods (IBAN, PAYPAY_AO, UNITEL_MONEY), terminal ANULADO lock, and immutable operator name", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const wsRef = aliceDb.collection("workspaces").doc(WORKSPACE_ID);

  await assertSucceeds(wsRef.set(buildWorkspace(ALICE_UID, ts)));
  await assertSucceeds(wsRef.update({ lastSequence: 1, updatedAt: new Date(Date.now() - 3000) }));

  const docRef = wsRef.collection("documents").doc("seq_1");
  await assertSucceeds(
    docRef.set(
      buildDocument(ALICE_UID, "Alice Silva", [ALICE_UID], 1, "FR 2026/0001", ts, {
        docType: "FATURA_RECIBO",
        status: "PAGO",
        paymentMethod: "UNITEL_MONEY",
        paymentDetails: "Unitel Money • ENTIDADE: 00930 | REFERÊNCIA: 945971149",
      })
    )
  );

  // Cannot tamper with issuedByName or docNumber
  await assertFails(
    docRef.update({
      issuedByName: "Outro Operador",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Void document (terminal lock)
  await assertSucceeds(
    docRef.update({
      status: "ANULADO",
      notes: "Anulada.",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Subsequent mutation fails
  await assertFails(
    docRef.update({
      status: "PAGO",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});
