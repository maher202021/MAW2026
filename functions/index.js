const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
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

    const tokenUid = String(request.auth.uid || "").trim();
    const tokenAccountId = String(request.auth.token?.accountId || "").trim();
    const tokenPhone = normalizeYemenPhoneDigits(request.auth.token?.phone || "");
    const currentUserIdClean = String(current.userId || "").trim();
    const walletSuffix = walletId.replace(/^wallet_/, "");
    const ownsWallet =
      currentUserIdClean === tokenUid ||
      walletId === `wallet_${tokenUid}` ||
      (tokenAccountId && (currentUserIdClean === tokenAccountId || walletSuffix === tokenAccountId)) ||
      (tokenPhone && (
        normalizeYemenPhoneDigits(currentUserIdClean) === tokenPhone ||
        normalizeYemenPhoneDigits(walletSuffix) === tokenPhone
      ));

    if (!isStaffUser && !ownsWallet) {
      throw new HttpsError("permission-denied", "Wallet ownership mismatch.");
    }
    if (current.status === "FROZEN") {
      throw new HttpsError("failed-precondition", "Wallet is frozen.");
    }

    let holdDocToUpdate = null;
    if (op === "CAPTURE_HOLD" || (op === "RELEASE_HOLD" && referenceNumber)) {
      let holdSnap = null;
      if (referenceNumber) {
        const directHoldRef = db.collection("wallet_transactions").document(referenceNumber);
        const directSnap = await tx.get(directHoldRef);
        if (directSnap.exists) {
          holdSnap = directSnap;
        } else {
          const querySnap = await tx.get(
            db.collection("wallet_transactions")
              .where("referenceNumber", "==", referenceNumber)
              .where("type", "==", "AUTHORIZE_HOLD")
              .where("status", "==", "PENDING_HOLD")
              .limit(1)
          );
          if (!querySnap.empty) {
            holdSnap = querySnap.docs[0];
          }
        }
      }
      if (op === "CAPTURE_HOLD") {
        if (!holdSnap || !holdSnap.exists) {
          throw new HttpsError("failed-precondition", "No pending authorization hold found for capture.");
        }
        const holdData = holdSnap.data() || {};
        if (
          holdData.status !== "PENDING_HOLD" ||
          holdData.type !== "AUTHORIZE_HOLD" ||
          String(holdData.walletId || "") !== walletId ||
          String(holdData.currency || "YER").toUpperCase() !== currency ||
          Number(holdData.amount || 0) < amount
        ) {
          throw new HttpsError("failed-precondition", "Authorization hold mismatch or already captured.");
        }
        holdDocToUpdate = { ref: holdSnap.ref, nextStatus: "CAPTURED" };
      } else if (op === "RELEASE_HOLD" && holdSnap && holdSnap.exists) {
        const holdData = holdSnap.data() || {};
        if (holdData.status === "PENDING_HOLD") {
          holdDocToUpdate = { ref: holdSnap.ref, nextStatus: "RELEASED" };
        } else if (holdData.status === "RELEASED" || holdData.status === "CAPTURED") {
          throw new HttpsError("failed-precondition", "Authorization hold has already been settled.");
        }
      }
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
    if (holdDocToUpdate) {
      tx.set(
        holdDocToUpdate.ref,
        { status: holdDocToUpdate.nextStatus, settledAt: now },
        { merge: true }
      );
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

function normalizeYemenPhoneDigits(rawPhone) {
  const digits = String(rawPhone || "").replace(/\D+/g, "");
  if (digits.startsWith("00967") && digits.length >= 12) return digits.slice(5);
  if (digits.startsWith("967") && digits.length >= 10) return digits.slice(3);
  if (digits.startsWith("0") && digits.length >= 10) return digits.slice(1);
  return digits;
}

function buildPhoneVariants(cleanDigits) {
  if (!cleanDigits) return [];
  return Array.from(
    new Set([
      cleanDigits,
      `0${cleanDigits}`,
      `+967${cleanDigits}`,
      `967${cleanDigits}`,
      `00967${cleanDigits}`
    ])
  ).slice(0, 10);
}

function isLooksLikeHashFormat(candidate) {
  const t = String(candidate || "").trim();
  if (!t) return false;
  if (t.includes(":")) {
    const parts = t.split(":");
    if (parts.length === 2 && parts[0].length >= 10 && parts[1].length >= 20) return true;
  }
  if (/^\$2[aby]\$/.test(t) || t.startsWith("pbkdf2:")) return true;
  if (/^[0-9a-fA-F]{64}$/.test(t)) return true;
  return false;
}

function verifyStoredUserPassword(plainInput, storedHash) {
  const trimmedInput = String(plainInput || "").trim();
  const trimmedStored = String(storedHash || "").trim();
  if (!trimmedInput || !trimmedStored || isLooksLikeHashFormat(trimmedInput)) {
    return false;
  }

  if (trimmedStored.includes(":")) {
    const parts = trimmedStored.split(":");
    if (parts.length === 2 && parts[0] && parts[1]) {
      try {
        const salt = Buffer.from(parts[0].trim(), "base64");
        const expected = Buffer.from(parts[1].trim(), "base64");
        if (salt.length >= 8 && expected.length >= 16) {
          for (const iterations of [12000, 10000]) {
            const derived = crypto.pbkdf2Sync(trimmedInput, salt, iterations, expected.length, "sha256");
            if (derived.length === expected.length && crypto.timingSafeEqual(derived, expected)) {
              return true;
            }
          }
          return false;
        }
      } catch (_) {
        return false;
      }
    }
  }

  if (/^[0-9a-fA-F]{64}$/.test(trimmedStored)) {
    const shaHex = crypto.createHash("sha256").update(trimmedInput, "utf8").digest("hex");
    return constantTimeEqualsHex(shaHex, trimmedStored);
  }

  // Legacy plaintext compatibility only when stored value is clearly not a hash
  if (!isLooksLikeHashFormat(trimmedStored)) {
    const a = Buffer.from(trimmedInput, "utf8");
    const b = Buffer.from(trimmedStored, "utf8");
    return a.length === b.length && a.length > 0 && crypto.timingSafeEqual(a, b);
  }
  return false;
}

exports.issuePhoneSessionToken = onCall({ enforceAppCheck: true }, async (request) => {
  const rawPhone = String(request.data?.phone || "").trim();
  const cleanPhone = normalizeYemenPhoneDigits(rawPhone);
  const mode = String(request.data?.mode || "LOGIN").toUpperCase().trim();
  const password = String(request.data?.password || "").trim();
  const accountId = String(request.data?.accountId || "").trim();
  const sessionSecret = String(request.data?.sessionSecret || "").trim();

  if (cleanPhone.length < 7) {
    throw new HttpsError("invalid-argument", "رقم الهاتف غير صالح.");
  }

  const variants = buildPhoneVariants(cleanPhone);
  let matchedDoc = null;
  let matchedCol = "";

  if (mode === "SESSION_REFRESH") {
    if (!accountId || accountId === "guest" || accountId.startsWith("USR_GUEST_")) {
      throw new HttpsError("invalid-argument", "معرف الحساب مطلوب لتحديث الجلسة.");
    }

    const authUid = String(request.auth?.uid || "").trim();
    const authPhone = normalizeYemenPhoneDigits(request.auth?.token?.phone || "");
    const authAccountId = String(request.auth?.token?.accountId || "").trim();
    const hasMatchingAuth = Boolean(
      request.auth &&
      (
        isPrivilegedAuth(request.auth) ||
        authAccountId === accountId ||
        (authPhone && authPhone === cleanPhone) ||
        authUid === `phone_${cleanPhone}`
      )
    );

    let hasValidSecret = false;
    if (!hasMatchingAuth) {
      if (!sessionSecret || sessionSecret.length < 32) {
        throw new HttpsError("permission-denied", "مطلوب مصادقة أو رمز جلسة صالح لتحديث التوكن.");
      }
      const secretDoc = await db.collection("user_session_secrets").doc(accountId).get();
      if (!secretDoc.exists) {
        throw new HttpsError("permission-denied", "لا توجد جلسة موثوقة مسجلة لهذا الحساب.");
      }
      const secretData = secretDoc.data() || {};
      const storedHash = String(secretData.secretHash || "");
      const storedPhone = normalizeYemenPhoneDigits(secretData.phone || "");
      const expiresAt = Number(secretData.expiresAt || 0);
      const presentedHash = crypto.createHash("sha256").update(sessionSecret, "utf8").digest("hex");
      if (
        !storedHash ||
        storedPhone !== cleanPhone ||
        Date.now() > expiresAt ||
        !constantTimeEqualsHex(presentedHash, storedHash)
      ) {
        throw new HttpsError("permission-denied", "رمز الجلسة منتهي الصلاحية أو غير صالح.");
      }
      hasValidSecret = true;
    }

    if (!hasMatchingAuth && !hasValidSecret) {
      throw new HttpsError("permission-denied", "فشل التحقق من هوية الجلسة.");
    }

    for (const col of ["providers", "stores", "registered_users", "users"]) {
      const snap = await db.collection(col).doc(accountId).get();
      if (!snap.exists) continue;
      const data = snap.data() || {};
      if (data.isDeleted === true || data.deleted === true) continue;
      const docPhone = normalizeYemenPhoneDigits(data.phone || "");
      if (docPhone === cleanPhone) {
        matchedDoc = snap;
        matchedCol = col;
        break;
      }
    }
    if (!matchedDoc) {
      throw new HttpsError("not-found", "لم يتم العثور على الحساب المطابق.");
    }
  } else {
    if (!password) {
      throw new HttpsError("invalid-argument", "كلمة المرور مطلوبة.");
    }
    const candidateCols = ["registered_users", "users", "providers", "stores"];
    for (const col of candidateCols) {
      const qSnap = await db.collection(col).where("phone", "in", variants).limit(5).get();
      const docs = [...qSnap.docs];
      if (docs.length === 0) {
        const directSnap = await db.collection(col).doc(cleanPhone).get();
        if (directSnap.exists) docs.push(directSnap);
      }
      for (const doc of docs) {
        const d = doc.data() || {};
        if (d.isDeleted === true || d.deleted === true) continue;
        const stored = String(d.passwordHash || d.password || "").trim();
        if (stored && verifyStoredUserPassword(password, stored)) {
          matchedDoc = doc;
          matchedCol = col;
          break;
        }
      }
      if (matchedDoc) break;
    }
    if (!matchedDoc) {
      throw new HttpsError("permission-denied", "بيانات الدخول غير صحيحة.");
    }
  }

  const docData = matchedDoc.data() || {};
  const existingUid = String(docData.uid || "").trim();
  const uid = existingUid || `phone_${cleanPhone}`;
  const resolvedRole = matchedCol === "providers"
    ? "PROVIDER"
    : matchedCol === "stores"
      ? "STORE_OWNER"
      : "CLIENT";

  if (!existingUid) {
    await matchedDoc.ref.set({ uid }, { merge: true }).catch(() => {});
  }

  let newSessionSecret = "";
  if (mode !== "SESSION_REFRESH") {
    newSessionSecret = crypto.randomBytes(32).toString("hex");
    const secretHash = crypto.createHash("sha256").update(newSessionSecret, "utf8").digest("hex");
    await db.collection("user_session_secrets").doc(matchedDoc.id).set({
      accountId: matchedDoc.id,
      phone: cleanPhone,
      uid,
      secretHash,
      updatedAt: Date.now(),
      expiresAt: Date.now() + 30 * 24 * 60 * 60 * 1000
    });
  }

  const customToken = await admin.auth().createCustomToken(uid, {
    role: resolvedRole,
    phone: cleanPhone,
    shortPhone: cleanPhone.slice(-6),
    accountId: matchedDoc.id
  });

  return {
    ok: true,
    uid,
    role: resolvedRole,
    accountId: matchedDoc.id,
    customToken,
    ...(newSessionSecret ? { sessionSecret: newSessionSecret } : {})
  };
});

function packUint16LE(val) {
  const b = Buffer.allocUnsafe(2);
  b.writeUInt16LE(val & 0xffff, 0);
  return b;
}

function packUint32LE(val) {
  const b = Buffer.allocUnsafe(4);
  b.writeUInt32LE(val >>> 0, 0);
  return b;
}

function packStringBytes(str) {
  const buf = Buffer.from(String(str || ""), "utf8");
  return Buffer.concat([packUint16LE(buf.length), buf]);
}

function packMapUint32(mapObj) {
  const keys = Object.keys(mapObj).map(Number).sort((a, b) => a - b);
  const parts = [packUint16LE(keys.length)];
  for (const k of keys) {
    parts.push(packUint16LE(k), packUint32LE(mapObj[k]));
  }
  return Buffer.concat(parts);
}

function crc32Unsigned(buf) {
  let crc = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    crc ^= buf[i];
    for (let j = 0; j < 8; j++) {
      const mask = -(crc & 1);
      crc = (crc >>> 1) ^ (0xedb88320 & mask);
    }
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function buildAgoraRtcToken006(appId, appCertificate, channelName, uidStr, privilegeExpiredTs) {
  const salt = crypto.randomInt(1, 0x7fffffff);
  const ts = Math.floor(Date.now() / 1000) + 24 * 3600;
  const privileges = {
    1: privilegeExpiredTs, // kJoinChannel
    2: privilegeExpiredTs, // kPublishAudioStream
    3: privilegeExpiredTs, // kPublishVideoStream
    4: privilegeExpiredTs  // kPublishDataStream
  };
  const messageRaw = Buffer.concat([
    packUint32LE(salt),
    packUint32LE(ts),
    packMapUint32(privileges)
  ]);

  const toSign = Buffer.concat([
    Buffer.from(appId, "utf8"),
    Buffer.from(channelName, "utf8"),
    Buffer.from(uidStr, "utf8"),
    messageRaw
  ]);
  const signature = crypto.createHmac("sha256", appCertificate).update(toSign).digest();
  const crcChannel = crc32Unsigned(Buffer.from(channelName, "utf8"));
  const crcUid = crc32Unsigned(Buffer.from(uidStr, "utf8"));

  const content = Buffer.concat([
    packStringBytes(signature.toString("binary")).slice(0, 0), // no-op guard
    packUint16LE(signature.length),
    signature,
    packUint32LE(crcChannel),
    packUint32LE(crcUid),
    packUint16LE(messageRaw.length),
    messageRaw
  ]);
  return `006${appId}${content.toString("base64")}`;
}

exports.generateAgoraToken = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required to join voice call.");
  }

  const channelName = String(request.data?.channelName || "").trim();
  const uidNum = Number(request.data?.uid || 0);
  if (!channelName || channelName.length > 64) {
    throw new HttpsError("invalid-argument", "Invalid Agora channelName.");
  }

  let appId = String(process.env.AGORA_APP_ID || "").trim();
  let appCert = String(process.env.AGORA_APP_CERTIFICATE || "").trim();

  if (!appId || !appCert) {
    const secretsDoc = await db.collection("admin_secrets").doc("api_keys").get().catch(() => null);
    if (secretsDoc && secretsDoc.exists) {
      appId = appId || String(secretsDoc.get("agoraAppId") || "").trim();
      appCert = appCert || String(secretsDoc.get("agoraAppCertificate") || "").trim();
    }
  }

  if (!appId || !appCert) {
    return {
      ok: false,
      configured: false,
      reason: "AGORA_NOT_CONFIGURED",
      token: "",
      appId
    };
  }

  const expiresAt = Math.floor(Date.now() / 1000) + 900; // 15 minutes
  const uidStr = Number.isFinite(uidNum) && uidNum > 0 ? String(Math.floor(uidNum)) : "0";
  const token = buildAgoraRtcToken006(appId, appCert, channelName, uidStr, expiresAt);

  return {
    ok: true,
    configured: true,
    token,
    appId,
    channelName,
    uid: uidStr,
    expiresAt
  };
});

function authMatchesAnyParticipant(auth, candidates) {
  if (!auth) return false;
  const uid = String(auth.uid || "").trim();
  const accountId = String(auth.token?.accountId || "").trim();
  const phone = normalizeYemenPhoneDigits(auth.token?.phone || "");
  const shortPhone = String(auth.token?.shortPhone || "").trim();
  const set = new Set((candidates || []).map((v) => String(v || "").trim()).filter(Boolean));
  if (uid && set.has(uid)) return true;
  if (accountId && set.has(accountId)) return true;
  if (phone) {
    for (const candidate of [phone, `user_${phone}`, `usr_${phone}`, `phone_${phone}`]) {
      if (set.has(candidate)) return true;
    }
  }
  if (shortPhone && (set.has(`user_${shortPhone}`) || set.has(`USR-${shortPhone}`))) return true;
  return false;
}

exports.deleteChatChannel = onCall({ enforceAppCheck: true }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication required.");
  }
  const channelId = String(request.data?.channelId || "").trim();
  if (!channelId) {
    throw new HttpsError("invalid-argument", "channelId is required.");
  }

  const channelRef = db.collection("chat_channels").document(channelId);
  const channelSnap = await channelRef.get();
  if (!channelSnap.exists) {
    return { ok: true, deletedMessages: 0 };
  }

  const data = channelSnap.data() || {};
  const participants = Array.isArray(data.participants) ? [...data.participants] : [];
  if (data.userId) participants.push(data.userId);
  if (data.providerId) participants.push(data.providerId);

  if (!isPrivilegedAuth(request.auth) && !authMatchesAnyParticipant(request.auth, participants)) {
    throw new HttpsError("permission-denied", "Only channel participants or staff can delete a chat channel.");
  }

  let deletedMessages = 0;
  const messagesCol = channelRef.collection("messages");
  while (true) {
    const snap = await messagesCol.limit(400).get();
    if (snap.empty) break;
    const batch = db.batch();
    snap.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    deletedMessages += snap.size;
    if (snap.size < 400) break;
  }

  await channelRef.delete();
  return { ok: true, deletedMessages };
});

function isPlainFcmToken(value) {
  const s = String(value || "").trim();
  return s.length >= 40 && !s.startsWith("gcm:") && !s.startsWith("gcmx:") && !s.startsWith("enc::");
}

exports.onNotificationCreated = onDocumentCreated("notifications/{notifId}", async (event) => {
  const snap = event.data;
  if (!snap) return;
  const data = snap.data() || {};
  if (data.fcmSent === true) return;

  const title = String(data.title || "إشعار جديد").trim().slice(0, 120);
  const body = String(data.message || data.body || "").trim().slice(0, 400);
  const targetType = String(data.targetType || "").toUpperCase().trim();
  const targetValue = String(data.targetValue || "").trim();
  const customerPhone = String(data.customerPhone || "").trim();
  const notifType = String(data.notificationType || "SYSTEM").trim();

  const tokenSet = new Set();

  async function collectTokensFromDoc(docSnap) {
    if (!docSnap || !docSnap.exists) return;
    const d = docSnap.data() || {};
    if (isPlainFcmToken(d.token)) tokenSet.add(String(d.token).trim());
    if (isPlainFcmToken(d.fcmToken)) tokenSet.add(String(d.fcmToken).trim());
  }

  try {
    const targetIds = [targetValue, data.targetUid, data.targetUserId, data.userId]
      .map((v) => String(v || "").trim())
      .filter((v) => v && v !== "ALL");

    for (const tid of targetIds) {
      await collectTokensFromDoc(await db.collection("fcm_tokens").document(tid).get().catch(() => null));
      const devicesSnap = await db.collection("fcm_tokens").document(tid).collection("devices").limit(5).get().catch(() => null);
      if (devicesSnap) {
        devicesSnap.docs.forEach((d) => {
          const t = d.get("token");
          if (isPlainFcmToken(t)) tokenSet.add(String(t).trim());
        });
      }
    }

    const phoneClean = normalizeYemenPhoneDigits(customerPhone || targetValue);
    if (phoneClean.length >= 7) {
      const variants = buildPhoneVariants(phoneClean);
      for (const col of ["registered_users", "providers", "stores"]) {
        const qSnap = await db.collection(col).where("phone", "in", variants).limit(5).get().catch(() => null);
        if (qSnap) {
          for (const d of qSnap.docs) {
            await collectTokensFromDoc(d);
            if (d.get("uid")) {
              await collectTokensFromDoc(await db.collection("fcm_tokens").document(String(d.get("uid"))).get().catch(() => null));
            }
          }
        }
      }
    }

    if (targetType === "ADMIN_ONLY" || targetType === "ADMIN" || targetType === "SUPERVISOR") {
      const staffTokens = await db.collection("fcm_tokens")
        .where("role", "in", ["OWNER", "ADMIN", "SUPERVISOR"])
        .limit(20)
        .get()
        .catch(() => null);
      if (staffTokens) {
        for (const d of staffTokens.docs) await collectTokensFromDoc(d);
      }
    }

    const tokens = Array.from(tokenSet).slice(0, 50);
    if (tokens.length > 0) {
      await admin.messaging().sendEachForMulticast({
        tokens,
        notification: { title, body },
        data: {
          title,
          body,
          notificationType: notifType,
          type: notifType === "PASSWORD_RECOVERY" ? "PASSWORD_RECOVERY" : notifType === "URGENT_REQUEST" ? "URGENT" : notifType,
          requestId: String(data.relatedRequestId || ""),
          requestCode: String(data.requestCode || ""),
          notifId: snap.id
        },
        android: { priority: "high" }
      });
    }

    await snap.ref.set({
      fcmSent: true,
      fcmDispatchedAt: Date.now(),
      fcmTargetCount: tokens.length
    }, { merge: true });
  } catch (err) {
    console.error("onNotificationCreated error:", err);
  }
});

