// Demo local: o JWT fica apenas em memoria e some ao recarregar a pagina.
let accessToken = null;
let currentDeviceId = null;

const $ = (id) => document.getElementById(id);

const elements = {
    enrollUsername: $("enrollUsername"),
    deviceName: $("deviceName"),
    enrollButton: $("enrollButton"),
    qrCode: $("qrCode"),
    qrPlaceholder: $("qrPlaceholder"),
    secretOutput: $("secretOutput"),
    deviceIdOutput: $("deviceIdOutput"),
    verifyDeviceId: $("verifyDeviceId"),
    totpCode: $("totpCode"),
    trustDevice: $("trustDevice"),
    verifyButton: $("verifyButton"),
    authMessage: $("authMessage"),
    jwtOutput: $("jwtOutput"),
    jwtHeader: $("jwtHeader"),
    jwtPayload: $("jwtPayload"),
    jwtSignature: $("jwtSignature"),
    jwtExpiry: $("jwtExpiry"),
    meButton: $("meButton"),
    meOutput: $("meOutput"),
    listButton: $("listButton"),
    devicesTable: $("devicesTable"),
    deviceMessage: $("deviceMessage")
};

elements.enrollButton.addEventListener("click", enrollDevice);
elements.verifyButton.addEventListener("click", verifyTotp);
elements.meButton.addEventListener("click", accessProtectedRoute);
elements.listButton.addEventListener("click", listDevices);

async function enrollDevice() {
    setLoading(elements.enrollButton, true);
    clearMessage(elements.authMessage);

    try {
        // Primeiro passo: pedir ao backend um segredo TOTP e um QR Code para vincular o app.
        const data = await requestJson("/api/devices/enroll", {
            method: "POST",
            body: {
                username: elements.enrollUsername.value.trim(),
                deviceName: elements.deviceName.value.trim()
            }
        });

        currentDeviceId = data.deviceId;
        elements.qrCode.src = data.qrCodeDataUri;
        elements.qrCode.hidden = false;
        elements.qrPlaceholder.hidden = true;
        elements.secretOutput.textContent = data.secretBase32;
        elements.deviceIdOutput.textContent = data.deviceId;
        elements.verifyDeviceId.value = data.deviceId;
        showMessage(elements.authMessage, data.message);
    } catch (error) {
        showMessage(elements.authMessage, error.message, true);
    } finally {
        setLoading(elements.enrollButton, false);
    }
}

async function verifyTotp() {
    setLoading(elements.verifyButton, true);

    try {
        // O codigo TOTP comprova a posse do dispositivo autenticador naquele instante.
        const data = await requestJson("/api/auth/verify-totp", {
            method: "POST",
            body: {
                username: elements.enrollUsername.value.trim(),
                deviceId: elements.verifyDeviceId.value.trim(),
                code: elements.totpCode.value.trim(),
                trustDevice: elements.trustDevice.checked
            }
        });

        // Depois da validacao TOTP, o JWT vira a credencial temporaria da sessao.
        accessToken = data.accessToken;
        currentDeviceId = elements.verifyDeviceId.value.trim();
        renderJwt(accessToken);
        showMessage(elements.authMessage, data.message);
    } catch (error) {
        showMessage(elements.authMessage, "Código inválido, expirado, reutilizado ou dispositivo revogado.", true);
    } finally {
        setLoading(elements.verifyButton, false);
    }
}

async function accessProtectedRoute() {
    if (!accessToken) {
        elements.meOutput.textContent = "Valide um TOTP primeiro para gerar o JWT.";
        return;
    }

    setLoading(elements.meButton, true);
    try {
        // Nesta chamada o TOTP nao vai junto; quem autoriza e o Bearer token.
        const data = await requestJson("/api/me", {
            headers: authHeaders()
        });
        elements.meOutput.textContent = JSON.stringify(data, null, 2);
    } catch (error) {
        elements.meOutput.textContent = error.message;
    } finally {
        setLoading(elements.meButton, false);
    }
}

async function listDevices() {
    if (!accessToken) {
        showMessage(elements.deviceMessage, "Gere um JWT antes de listar dispositivos.", true);
        return;
    }

    setLoading(elements.listButton, true);
    try {
        const devices = await requestJson("/api/devices", {
            headers: authHeaders()
        });
        renderDevices(devices);
        showMessage(elements.deviceMessage, "Dispositivos carregados.");
    } catch (error) {
        showMessage(elements.deviceMessage, error.message, true);
    } finally {
        setLoading(elements.listButton, false);
    }
}

async function revokeDevice(deviceId) {
    if (!accessToken) {
        showMessage(elements.deviceMessage, "Gere um JWT antes de revogar dispositivos.", true);
        return;
    }

    try {
        const data = await requestJson(`/api/devices/${encodeURIComponent(deviceId)}/revoke`, {
            method: "POST",
            headers: authHeaders()
        });
        // Revogar afeta novas autenticacoes TOTP daquele deviceId.
        showMessage(elements.deviceMessage, data.message);
        await listDevices();
    } catch (error) {
        showMessage(elements.deviceMessage, error.message, true);
    }
}

async function requestJson(url, options = {}) {
    const headers = {
        "Accept": "application/json",
        ...(options.body ? {"Content-Type": "application/json"} : {}),
        ...(options.headers || {})
    };

    const response = await fetch(url, {
        method: options.method || "GET",
        headers,
        body: options.body ? JSON.stringify(options.body) : undefined
    });

    const text = await response.text();
    const data = text ? JSON.parse(text) : {};

    if (!response.ok) {
        throw new Error(data.message || data.error || "Falha na requisição da demo.");
    }

    return data;
}

function renderJwt(token) {
    // Decodificacao didatica: mostra as partes do JWT, mas a validacao real fica no backend.
    const parts = token.split(".");
    const header = decodeJwtPart(parts[0]);
    const payload = decodeJwtPart(parts[1]);

    elements.jwtOutput.classList.remove("jwt-empty");
    elements.jwtOutput.innerHTML = `
        <span class="jwt-part jwt-header-part" title="Header">${escapeHtml(parts[0])}</span>
        <span class="jwt-dot">.</span>
        <span class="jwt-part jwt-payload-part" title="Payload">${escapeHtml(parts[1])}</span>
        <span class="jwt-dot">.</span>
        <span class="jwt-part jwt-signature-part" title="Signature">${escapeHtml(parts[2] || "")}</span>
    `;
    elements.jwtHeader.textContent = JSON.stringify(header, null, 2);
    elements.jwtPayload.textContent = JSON.stringify(payload, null, 2);
    elements.jwtSignature.textContent = parts[2] || "-";

    const expiresAt = payload.exp ? new Date(payload.exp * 1000) : null;
    elements.jwtExpiry.textContent = expiresAt
        ? `Expiração: ${expiresAt.toLocaleString()}`
        : "Expiração: não informada";
}

function decodeJwtPart(part) {
    const base64 = part.replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64.padEnd(base64.length + (4 - base64.length % 4) % 4, "=");
    const json = decodeURIComponent(
        atob(padded)
            .split("")
            .map((char) => `%${char.charCodeAt(0).toString(16).padStart(2, "0")}`)
            .join("")
    );
    return JSON.parse(json);
}

function renderDevices(devices) {
    if (!devices.length) {
        elements.devicesTable.innerHTML = `<tr><td colspan="6">Nenhum dispositivo vinculado.</td></tr>`;
        return;
    }

    elements.devicesTable.innerHTML = devices.map((device) => `
        <tr>
            <td>${escapeHtml(device.deviceId)}</td>
            <td>${escapeHtml(device.deviceName)}</td>
            <td>${new Date(device.createdAt).toLocaleString()}</td>
            <td>${device.revoked ? "sim" : "não"}</td>
            <td>${device.lastUsedTimeStep ?? "-"}</td>
            <td>
                <button ${device.revoked ? "disabled" : ""} data-revoke="${escapeHtml(device.deviceId)}">
                    Revogar
                </button>
            </td>
        </tr>
    `).join("");

    document.querySelectorAll("[data-revoke]").forEach((button) => {
        button.addEventListener("click", () => revokeDevice(button.dataset.revoke));
    });
}

function authHeaders() {
    // Formato esperado pelo filtro JWT do Spring: Authorization: Bearer <token>.
    return {
        "Authorization": `Bearer ${accessToken}`
    };
}

function showMessage(element, text, isError = false) {
    element.hidden = false;
    element.textContent = text;
    element.classList.toggle("error", isError);
}

function clearMessage(element) {
    element.hidden = true;
    element.textContent = "";
    element.classList.remove("error");
}

function setLoading(button, loading) {
    button.disabled = loading;
}

function escapeHtml(value) {
    return String(value)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
