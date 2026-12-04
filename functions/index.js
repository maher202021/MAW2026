const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
const crypto = require("crypto");

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();

const OWNER_EMAILS = new Set(["mah73646@gmail.com"]);
const ADMIN_EMAILS = new Set(["meh777644@gmail.com"]);
const ALLOWED_API_KEYS = new Set([
  "geminiApiKey",
  "openaiApiKey",
  "selectedAiModel",
  "osmTilesEndpoint",
  "nominatimApiKey",
  "selectedMapEngine",
  "kuraimiToken",
  "jawwalPayKey",
  "floosakKey",
  "oneCashKey",
  "webhookUrl",
  "whatsappToken",
  "smsGatewayKey",
  "customKeysJson"
]);

function isPrivilegedAuth(auth) {
  if (!auth) return false;
  const email = String(auth.token?.email || "").toLowerCase().trim();
  const emailVerified = auth.token?.email_verified === true;
  const role = String(auth.token?.role || "").toUpperCase().trim();
  return (
    auth.token?.isOwner === true ||
    auth.token?.isSuperAdmin === true ||
    auth.token?.admin === true ||
    role === "OWNER" ||
    role === "SUPER_ADMIN" ||
    role === "MAIN_ADMIN" ||
    role === "ADMIN" ||
    (emailVerified && (OWNER_EMAILS.has(email) || ADMIN_EMAILS.has(email)))
  );
}

function constantTimeEqualsHex(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const bufA = Buffer.from(a.trim().toLowerCase(), "utf8");
  const bufB = Buffer.from(b.trim().toLowerCase(), "utf8");
  if (bufA.length !== bufB.length || bufA.length === 0) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function verifyHmacSignature(rawBodyBuffer, signatureHeader, secret) {
  if (!secret || !signatureHeader || !rawBodyBuffer) return false;
  const computed = crypto
    .createHmac("sha256", secret)
    .update(rawBodyBuffer)
    .digest("hex");
  const cleanedHeader = String(signatureHeader).replace(/^sha256=/i, "").trim();
  return constantTimeEqualsHex(computed, cleanedHeader);
}

exports.getApiKey = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const keyName = String(request.data?.keyName || "").trim();
  if (!ALLOWED_API_KEYS.has(keyName)) {
    throw new HttpsError("invalid-argument", "Unsupported API key name.");
  }

  const secretKeys = new Set([
    "kuraimiToken",
    "jawwalPayKey",
    "floosakKey",
    "oneCashKey",
    "whatsappToken",
    "smsGatewayKey",
    "openaiApiKey",
    "customKeysJson"
  ]);

  if (secretKeys.has(keyName) && !isPrivilegedAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Staff privileges required.");
  }

  if (keyName === "geminiApiKey" && process.env.GEMINI_API_KEY) {
    return { value: process.env.GEMINI_API_KEY };
  }

  const doc = await db.collection("admin_secrets").doc("api_keys").get();
  const value = doc.exists ? String(doc.get(keyName) || "") : "";
  return { value };
});

exports.setApiKey = onCall({ enforceAppCheck: true }, async (request) => {
  if (!isPrivilegedAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }
  const keyName = String(request.data?.keyName || "").trim();
  const value = String(request.data?.value ?? "");
  if (!ALLOWED_API_KEYS.has(keyName)) {
    throw new HttpsError("invalid-argument", "Unsupported API key name.");
  }

  await db
    .collection("admin_secrets")
    .doc("api_keys")
    .set(
      {
        [keyName]: value,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        updatedBy: request.auth.uid
      },
      { merge: true }
    );

  return { success: true };
});

exports.setupInitialAdminClaims = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  if (request.auth.token?.email_verified !== true) {
    throw new HttpsError("permission-denied", "Verified email required.");
  }
  const email = String(request.auth.token?.email || "").toLowerCase().trim();
  const expectedBootstrapSecret = process.env.ADMIN_BOOTSTRAP_SECRET || "";
  const providedSecret = String(request.data?.secret || "");

  if (expectedBootstrapSecret && providedSecret !== expectedBootstrapSecret && !isPrivilegedAuth(request.auth)) {
    throw new HttpsError("permission-denied", "Invalid bootstrap authorization.");
  }

  let claims = null;
  if (OWNER_EMAILS.has(email)) {
    claims = { role: "OWNER", isOwner: true, isSuperAdmin: true, admin: true };
  } else if (ADMIN_EMAILS.has(email)) {
    claims = { role: "ADMIN", isAdmin: true, admin: true };
  } else {
    throw new HttpsError("permission-denied", "Account not eligible for admin claims.");
  }

  await admin.auth().setCustomUserClaims(request.auth.uid, claims);
  return { success: true, role: claims.role };
});

exports.verifyAdminLogin = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Firebase session required.");
  }
  const email = String(request.auth.token?.email || "").toLowerCase().trim();
  const emailVerified = request.auth.token?.email_verified === true;
  const claims = request.auth.token || {};
  const role = String(claims.role || "").toUpperCase();

  const isSuperAdmin =
    claims.isOwner === true ||
    claims.isSuperAdmin === true ||
    role === "OWNER" ||
    role === "SUPER_ADMIN" ||
    (emailVerified && OWNER_EMAILS.has(email));

  const isAdmin =
    isSuperAdmin ||
    claims.admin === true ||
    claims.isAdmin === true ||
    role === "ADMIN" ||
    (emailVerified && ADMIN_EMAILS.has(email));

  if (!isAdmin) {
    throw new HttpsError("permission-denied", "Insufficient administrative permissions.");
  }

  return {
    success: true,
    isSuperAdmin,
    isAdmin,
    role: isSuperAdmin ? "OWNER" : "ADMIN"
  };
});

exports.walletOperation = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const op = String(request.data?.operation || "").toUpperCase().trim();
  const walletId = String(request.data?.walletId || "").trim();
  const targetWalletId = String(request.data?.targetWalletId || "").trim();
  const currency = String(request.data?.currency || "YER").toUpperCase().trim();
  const amount = Number(request.data?.amount);
  const note = String(request.data?.note || "").trim().slice(0, 200);
  const referenceNumber = String(request.data?.referenceNumber || "").trim().slice(0, 80);

  if (!walletId || !Number.isFinite(amount) || amount <= 0) {
    throw new HttpsError("invalid-argument", "Invalid walletId or amount.");
  }
  if (currency === "YER" && !Number.isInteger(amount)) {
    throw new HttpsError("invalid-argument", "YER currency does not allow decimals.");
  }
  if (!["YER", "USD", "SAR"].includes(currency)) {
    throw new HttpsError("invalid-argument", "Unsupported currency.");
  }
  if (!["DEPOSIT", "WITHDRAWAL", "TRANSFER", "AUTHORIZE_HOLD", "CAPTURE_HOLD", "RELEASE_HOLD"].includes(op)) {
    throw new HttpsError("invalid-argument", "Unsupported wallet operation.");
  }

  const isStaffUser = isPrivilegedAuth(request.auth);
  if ((op === "DEPOSIT" || op === "RELEASE_HOLD") && !isStaffUser) {
    throw new HttpsError("permission-denied", "Only verified server webhooks or staff can credit wallets directly.");
  }

  const balanceField = currency === "USD" ? "balanceUsd" : currency === "SAR" ? "balanceSar" : "balanceYer";
  const now = Date.now();
  const walletRef = db.collection("wallets").document(walletId);

  return await db.runTransaction(async (tx) => {
    const walletSnap = await tx.get(walletRef);
    const current = walletSnap.exists
      ? walletSnap.data()
      : {
          id: walletId,
          userId: walletId.replace(/^wallet_/, ""),
          type: "USER",
          balanceYer: 0,
          balanceUsd: 0,
          balanceSar: 0,
          balance: 0,
          currency: "YER",
          status: "ACTIVE",
          createdAt: now
        };

    if (!isStaffUser && current.userId !== request.auth.uid && walletId !== `wallet_${request.auth.uid}`) {
      throw new HttpsError("permission-denied", "Wallet ownership mismatch.");
    }
    if (current.status === "FROZEN") {
      throw new HttpsError("failed-precondition", "Wallet is frozen.");
    }

    let receiverSnap = null;
    let receiverRef = null;
    if (op === "TRANSFER" || op === "CAPTURE_HOLD") {
      if (!targetWalletId || targetWalletId === walletId) {
        throw new HttpsError("invalid-argument", "Valid distinct targetWalletId is required.");
      }
      receiverRef = db.collection("wallets").document(targetWalletId);
      receiverSnap = await tx.get(receiverRef);
    }

    const currentAvail = Number(current[balanceField] || 0);
    let updatedSender = { ...current, updatedAt: now };

    if (op === "WITHDRAWAL" || op === "TRANSFER" || op === "AUTHORIZE_HOLD") {
      if (currentAvail < amount) {
        throw new HttpsError("failed-precondition", "Insufficient balance.");
      }
      updatedSender[balanceField] = currentAvail - amount;
    } else if (op === "DEPOSIT" || op === "RELEASE_HOLD") {
      updatedSender[balanceField] = currentAvail + amount;
    }
    updatedSender.balance = updatedSender.balanceYer || 0;

    if (op !== "CAPTURE_HOLD") {
      tx.set(walletRef, updatedSender, { merge: true });
    }

    if ((op === "TRANSFER" || op === "CAPTURE_HOLD") && receiverRef) {
      const rec = receiverSnap && receiverSnap.exists
        ? receiverSnap.data()
        : {
            id: targetWalletId,
            userId: targetWalletId.replace(/^wallet_/, ""),
            type: "PROVIDER",
            balanceYer: 0,
            balanceUsd: 0,
            balanceSar: 0,
            balance: 0,
            currency: "YER",
            status: "ACTIVE",
            createdAt: now
          };
      if (rec.status === "FROZEN") {
        throw new HttpsError("failed-precondition", "Recipient wallet is frozen.");
      }
      const recAvail = Number(rec[balanceField] || 0);
      const updatedRec = { ...rec, [balanceField]: recAvail + amount, updatedAt: now };
      updatedRec.balance = updatedRec.balanceYer || 0;
      tx.set(receiverRef, updatedRec, { merge: true });
    }

    const txId = `TXN-${crypto.randomUUID().slice(0, 8).toUpperCase()}`;
    const txPayload = {
      id: txId,
      walletId: op === "CAPTURE_HOLD" ? targetWalletId : walletId,
      userId: op === "CAPTURE_HOLD" ? targetWalletId.replace(/^wallet_/, "") : updatedSender.userId,
      type: op,
      amount,
      balanceAfter: updatedSender[balanceField],
      currency,
      targetWalletId: targetWalletId || "",
      referenceNumber,
      note: note || op,
      timestamp: now,
      status: op === "AUTHORIZE_HOLD" ? "PENDING_HOLD" : "COMPLETED"
    };
    tx.set(db.collection("wallet_transactions").document(txId), txPayload);

    return { ok: true, transaction: txPayload, wallet: updatedSender };
  });
});

async function handleVerifiedPaymentWebhook(providerName, secretEnvName, req, res) {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method Not Allowed" });
    return;
  }

  const secret = process.env[secretEnvName] || "";
  const signature = req.get("x-webhook-signature") || req.get("x-signature") || "";
  if (!verifyHmacSignature(req.rawBody, signature, secret)) {
    res.status(401).json({ error: "Invalid webhook signature" });
    return;
  }

  const { referenceId, walletId, amount, currency = "YER", status } = req.body || {};
  const numericAmount = Number(amount);
  if (!referenceId || !walletId || !Number.isFinite(numericAmount) || numericAmount <= 0) {
    res.status(400).json({ error: "Invalid payment payload" });
    return;
  }
  if (String(status).toUpperCase() !== "SUCCESS" && String(status).toUpperCase() !== "COMPLETED") {
    res.status(200).json({ acknowledged: true, credited: false });
    return;
  }

  const cur = String(currency).toUpperCase();
  const txDocId = `WH_${providerName}_${String(referenceId).replace(/[^a-zA-Z0-9_-]/g, "")}`;
  const txRef = db.collection("wallet_transactions").document(txDocId);
  const walletRef = db.collection("wallets").document(String(walletId));

  try {
    const result = await db.runTransaction(async (tx) => {
      const existingTx = await tx.get(txRef);
      if (existingTx.exists) {
        return { duplicate: true };
      }

      const walletSnap = await tx.get(walletRef);
      const wallet = walletSnap.exists
        ? walletSnap.data()
        : {
            id: String(walletId),
            userId: String(walletId).replace(/^wallet_/, ""),
            type: "USER",
            balanceYer: 0,
            balanceUsd: 0,
            balanceSar: 0,
            balance: 0,
            currency: "YER",
            status: "ACTIVE"
          };

      if (wallet.status === "FROZEN") {
        throw new Error("WALLET_FROZEN");
      }

      const newYer = cur === "YER" ? (wallet.balanceYer || 0) + numericAmount : (wallet.balanceYer || 0);
      const newUsd = cur === "USD" ? (wallet.balanceUsd || 0) + numericAmount : (wallet.balanceUsd || 0);
      const newSar = cur === "SAR" ? (wallet.balanceSar || 0) + numericAmount : (wallet.balanceSar || 0);
      const now = Date.now();

      tx.set(
        walletRef,
        {
          ...wallet,
          balanceYer: newYer,
          balanceUsd: newUsd,
          balanceSar: newSar,
          balance: newYer,
          updatedAt: now
        },
        { merge: true }
      );

      tx.set(txRef, {
        id: txDocId,
        walletId: String(walletId),
        userId: wallet.userId || String(walletId).replace(/^wallet_/, ""),
        type: "DEPOSIT",
        amount: numericAmount,
        balanceAfter: cur === "USD" ? newUsd : cur === "SAR" ? newSar : newYer,
        currency: cur,
        referenceNumber: String(referenceId),
        paymentMethod: providerName,
        note: `إيداع إلكتروني موثق عبر ${providerName}`,
        timestamp: now,
        status: "COMPLETED"
      });

      return { duplicate: false };
    });

    res.status(200).json({ ok: true, ...result });
  } catch (err) {
    res.status(409).json({ error: err.message || "Transaction conflict" });
  }
}

exports.kuraimiWebhook = onRequest((req, res) =>
  handleVerifiedPaymentWebhook("KURAIMI", "KURAIMI_WEBHOOK_SECRET", req, res)
);

exports.jawwalPayWebhook = onRequest((req, res) =>
  handleVerifiedPaymentWebhook("JAWWAL_PAY", "JAWWAL_PAY_WEBHOOK_SECRET", req, res)
);

exports.floosakWebhook = onRequest((req, res) =>
  handleVerifiedPaymentWebhook("FLOOSAK", "FLOOSAK_WEBHOOK_SECRET", req, res)
);

exports.oneCashWebhook = onRequest((req, res) =>
  handleVerifiedPaymentWebhook("ONE_CASH", "ONE_CASH_WEBHOOK_SECRET", req, res)
);
