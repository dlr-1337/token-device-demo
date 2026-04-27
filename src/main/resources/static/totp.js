const $ = (id) => document.getElementById(id);

const qrFile = $("qrFile");
const pasteZone = $("pasteZone");
const qrPreview = $("qrPreview");
const qrPreviewPlaceholder = $("qrPreviewPlaceholder");
const qrCanvas = $("qrCanvas");
const message = $("totpMessage");
const codeOutput = $("totpCodeOutput");
const copyButton = $("copyTotpButton");
const timerBar = $("totpTimerBar");
const timerText = $("totpTimerText");
const otpauthOutput = $("otpauthOutput");
const labelOutput = $("totpLabel");
const issuerOutput = $("totpIssuer");
const algorithmOutput = $("totpAlgorithm");
const digitsOutput = $("totpDigits");
const periodOutput = $("totpPeriod");
const secretOutput = $("totpSecret");

let account = null;
let lastCode = "";

qrFile.addEventListener("change", async () => {
    const file = qrFile.files?.[0];
    if (file) {
        await decodeQrImage(file);
    }
});

pasteZone.addEventListener("paste", async (event) => {
    event.preventDefault();
    const imageItem = [...event.clipboardData.items].find((item) => item.type.startsWith("image/"));
    if (!imageItem) {
        showMessage("Cole uma imagem do QR Code, não apenas texto.", true);
        return;
    }
    await decodeQrImage(imageItem.getAsFile());
});

copyButton.addEventListener("click", async () => {
    if (!lastCode) {
        return;
    }
    await navigator.clipboard.writeText(lastCode);
    showMessage("Código copiado. Cole na tela principal para validar o TOTP.");
});

setInterval(updateTotp, 250);

async function decodeQrImage(file) {
    if (!window.jsQR) {
        showMessage("Biblioteca jsQR não carregou. Verifique a conexão com a internet.", true);
        return;
    }

    try {
        const bitmap = await createImageBitmap(file);
        const context = qrCanvas.getContext("2d", {willReadFrequently: true});
        qrCanvas.width = bitmap.width;
        qrCanvas.height = bitmap.height;
        context.drawImage(bitmap, 0, 0);

        qrPreview.src = URL.createObjectURL(file);
        qrPreview.hidden = false;
        qrPreviewPlaceholder.hidden = true;

        const imageData = context.getImageData(0, 0, qrCanvas.width, qrCanvas.height);
        const decoded = jsQR(imageData.data, imageData.width, imageData.height);
        if (!decoded) {
            showMessage("Não consegui encontrar um QR Code nessa imagem.", true);
            return;
        }

        account = parseOtpAuthUri(decoded.data);
        renderAccount(account);
        showMessage("QR Code lido. O código TOTP será atualizado automaticamente.");
        await updateTotp();
    } catch (error) {
        showMessage(error.message || "Falha ao ler o QR Code.", true);
    }
}

function parseOtpAuthUri(value) {
    const uri = new URL(value);
    if (uri.protocol !== "otpauth:" || uri.hostname !== "totp") {
        throw new Error("O QR Code não contém uma URI otpauth://totp válida.");
    }

    const params = uri.searchParams;
    const secret = normalizeSecret(params.get("secret"));
    if (!secret) {
        throw new Error("A URI otpauth não possui secret Base32.");
    }

    const digits = Number(params.get("digits") || "6");
    const period = Number(params.get("period") || "30");
    const algorithm = (params.get("algorithm") || "SHA1").toUpperCase();
    if (algorithm !== "SHA1") {
        throw new Error("Esta demo aceita apenas TOTP com SHA1.");
    }
    if (!Number.isInteger(digits) || digits < 6 || digits > 8) {
        throw new Error("Quantidade de dígitos TOTP inválida para a demo.");
    }
    if (!Number.isInteger(period) || period <= 0) {
        throw new Error("Período TOTP inválido.");
    }

    return {
        label: decodeURIComponent(uri.pathname.replace(/^\//, "")),
        issuer: params.get("issuer") || "-",
        secret,
        digits,
        period,
        algorithm
    };
}

function renderAccount(data) {
    otpauthOutput.textContent = `otpauth://totp/${encodeURIComponent(data.label)}?secret=${data.secret}&issuer=${encodeURIComponent(data.issuer)}&algorithm=${data.algorithm}&digits=${data.digits}&period=${data.period}`;
    labelOutput.textContent = data.label;
    issuerOutput.textContent = data.issuer;
    algorithmOutput.textContent = data.algorithm;
    digitsOutput.textContent = String(data.digits);
    periodOutput.textContent = `${data.period} segundos`;
    secretOutput.textContent = data.secret;
    copyButton.disabled = false;
}

async function updateTotp() {
    if (!account) {
        return;
    }

    const unixSeconds = Math.floor(Date.now() / 1000);
    const secondsElapsed = unixSeconds % account.period;
    const secondsLeft = account.period - secondsElapsed;
    const progress = Math.max(0, Math.min(100, (secondsLeft / account.period) * 100));

    timerBar.style.width = `${progress}%`;
    timerText.textContent = `Expira em ${secondsLeft}s · time-step ${Math.floor(unixSeconds / account.period)}`;

    const code = await generateTotp(account.secret, account.period, account.digits);
    if (code !== lastCode) {
        lastCode = code;
        codeOutput.textContent = code;
    }
}

async function generateTotp(secretBase32, period, digits) {
    const keyBytes = base32Decode(secretBase32);
    const timeStep = Math.floor(Date.now() / 1000 / period);
    const counter = new ArrayBuffer(8);
    const view = new DataView(counter);
    view.setUint32(0, Math.floor(timeStep / 0x100000000));
    view.setUint32(4, timeStep >>> 0);

    const key = await crypto.subtle.importKey(
        "raw",
        keyBytes,
        {name: "HMAC", hash: "SHA-1"},
        false,
        ["sign"]
    );
    const signature = new Uint8Array(await crypto.subtle.sign("HMAC", key, counter));
    const offset = signature[signature.length - 1] & 0x0f;
    const binary = ((signature[offset] & 0x7f) << 24)
        | ((signature[offset + 1] & 0xff) << 16)
        | ((signature[offset + 2] & 0xff) << 8)
        | (signature[offset + 3] & 0xff);

    return String(binary % (10 ** digits)).padStart(digits, "0");
}

function base32Decode(secret) {
    const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    const clean = normalizeSecret(secret);
    let bits = "";
    for (const char of clean) {
        const value = alphabet.indexOf(char);
        if (value === -1) {
            throw new Error(`Caractere inválido no secret Base32: ${char}`);
        }
        bits += value.toString(2).padStart(5, "0");
    }

    const bytes = [];
    for (let i = 0; i + 8 <= bits.length; i += 8) {
        bytes.push(parseInt(bits.slice(i, i + 8), 2));
    }
    return new Uint8Array(bytes);
}

function normalizeSecret(secret) {
    return (secret || "").replace(/\s|=/g, "").toUpperCase();
}

function showMessage(text, isError = false) {
    message.hidden = false;
    message.textContent = text;
    message.classList.toggle("error", isError);
}
