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
  const role = String(auth.token?.role || "").toUpperCase().trim();
  return (
    auth.token?.isOwner === true ||
    auth.token?.isSuperAdmin === true ||
    auth.token?.admin === true ||
    role === "OWNER" ||
    role === "SUPER_ADMIN" ||
    role === "MAIN_ADMIN" ||
    role === "ADMIN" ||
    OWNER_EMAILS.has(email) ||
    ADMIN_EMAILS.has(email)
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
  const claims = request.auth.token || {};
  const role = String(claims.role || "").toUpperCase();

  const isSuperAdmin =
    claims.isOwner === true ||
    claims.isSuperAdmin === true ||
    role === "OWNER" ||
    role === "SUPER_ADMIN" ||
    OWNER_EMAILS.has(email);

  const isAdmin =
    isSuperAdmin ||
    claims.admin === true ||
    claims.isAdmin === true ||
    role === "ADMIN" ||
    ADMIN_EMAILS.has(email);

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
