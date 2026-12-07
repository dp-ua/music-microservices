import Keycloak from './vendor/keycloak.js';

const config = window.APP_CONFIG;
const keycloak = new Keycloak({url: config.keycloakUrl, realm: config.realm, clientId: config.clientId});

// Dev helper: the access token is mirrored to localStorage ("access_token") for manual tests (Postman, curl).
// Do not do this in production: localStorage is readable by any script on the page.
const TOKEN_KEY = 'access_token';
function saveToken() {
    if (keycloak.authenticated && keycloak.token) {
        localStorage.setItem(TOKEN_KEY, keycloak.token);
    } else {
        localStorage.removeItem(TOKEN_KEY);
    }
}
keycloak.onAuthSuccess = saveToken;
keycloak.onAuthRefreshSuccess = saveToken;
keycloak.onAuthLogout = saveToken;
window.keycloak = keycloak;

const $ = (id) => document.getElementById(id);
let audioUrl = null;

/**
 * The page is open for everybody. Without a login the requests go without a token (the API answers 401).
 * After a login (authorization code + PKCE) every request carries the access token, and the API decides by the
 * role of the token: 403 when the role is not enough, success when it is.
 */
function bindControls() {
    $('login').addEventListener('click', () => keycloak.login());
    $('logout').addEventListener('click', () => keycloak.logout({redirectUri: window.location.origin + '/'}));
    $('upload-form').addEventListener('submit', upload);
    $('find-form').addEventListener('submit', find);
    $('delete-form').addEventListener('submit', remove);
}

function renderUser() {
    const authenticated = keycloak.authenticated === true;
    const roles = (keycloak.tokenParsed?.realm_access?.roles ?? []).filter((r) => r === 'ADMIN' || r === 'USER');
    $('user-name').textContent = authenticated ? keycloak.tokenParsed?.preferred_username ?? '' : 'not logged in';
    $('user-roles').textContent = roles.join(', ') || 'no role';
    $('user-roles').hidden = !authenticated;
    $('login').hidden = authenticated;
    $('logout').hidden = !authenticated;
}

/** Calls the API. The token is added only when the user is logged in. Every call is written to the log. */
async function api(path, options = {}) {
    const headers = {...options.headers};
    if (keycloak.authenticated) {
        try {
            // renews the token when it expires in less than 30 seconds
            await keycloak.updateToken(30);
            headers.Authorization = `Bearer ${keycloak.token}`;
        } catch {
            // the session is over: the request goes without a token and the API says 401
        }
    }
    const method = options.method ?? 'GET';
    let response;
    try {
        response = await fetch(config.apiBase + path, {...options, headers});
    } catch (error) {
        log(method, path, 0, `network error: ${error.message}`);
        throw error;
    }
    return response;
}

/** Writes "METHOD path -> status message" to the list of requests, newest first. */
function log(method, path, status, text, traceId = null) {
    const item = document.createElement('li');
    item.className = status >= 200 && status < 300 ? 'ok' : 'error';
    item.textContent = `${method} ${path} \u2192 ${status || 'ERR'} ${text}`.trim();
    if (traceId) {
        const url = `${config.grafanaUrl}/d/logs-trace/logs-by-trace-id?var-traceId=${encodeURIComponent(traceId)}&from=now-1h&to=now`;
        const link = document.createElement('a');
        link.href = url;
        link.target = '_blank';
        link.rel = 'noopener';
        link.textContent = `trace ${traceId}`;
        item.append(' | ', link);
    }
    $('log').prepend(item);
}

async function describe(response) {
    try {
        const body = await response.clone().json();
        return body.errorMessage ?? JSON.stringify(body);
    } catch {
        return response.statusText;
    }
}

async function report(method, path, response) {
    log(method, path, response.status, await describe(response), response.headers.get('X-Trace-Id'));
}

async function upload(event) {
    event.preventDefault();
    const file = $('file').files[0];
    if (!file) {
        return;
    }
    const response = await api('/resources', {
        method: 'POST',
        headers: {'Content-Type': 'audio/mpeg'},
        body: file
    });
    await report('POST', '/resources', response);
    if (response.ok) {
        const {id} = await response.clone().json();
        $('song-id').value = id;
        $('delete-id').value = id;
    }
}

async function find(event) {
    event.preventDefault();
    const id = $('song-id').value;
    hideSong();

    const metadataPath = `/songs/${id}`;
    const metadataResponse = await api(metadataPath);
    await report('GET', metadataPath, metadataResponse);
    if (!metadataResponse.ok) {
        return;
    }
    const song = await metadataResponse.json();
    for (const field of ['id', 'name', 'artist', 'album', 'duration', 'year']) {
        $(`m-${field}`).textContent = song[field] ?? '';
    }
    $('song').hidden = false;
    $('delete-id').value = id;

    // the file itself, played from a blob (the browser cannot send the header to <audio src>)
    const filePath = `/resources/${id}`;
    const fileResponse = await api(filePath);
    log('GET', filePath, fileResponse.status, fileResponse.ok ? 'audio/mpeg' : await describe(fileResponse),
        fileResponse.headers.get('X-Trace-Id'));
    if (fileResponse.ok) {
        audioUrl = URL.createObjectURL(await fileResponse.blob());
        $('player').src = audioUrl;
    }
}

async function remove(event) {
    event.preventDefault();
    const path = `/resources?id=${$('delete-id').value}`;
    const response = await api(path, {method: 'DELETE'});
    await report('DELETE', path, response);
    if (response.ok) {
        hideSong();
    }
}

function hideSong() {
    $('song').hidden = true;
    $('player').removeAttribute('src');
    if (audioUrl) {
        URL.revokeObjectURL(audioUrl);
        audioUrl = null;
    }
}

try {
    // check-sso: finds out whether there is a session, but does not force a login
    await keycloak.init({onLoad: 'check-sso', pkceMethod: 'S256', checkLoginIframe: false});
    saveToken();
    renderUser();
    bindControls();
} catch (error) {
    const failure = document.createElement('p');
    failure.className = 'error';
    failure.style.padding = '16px';
    failure.textContent = `Keycloak is not available: ${String(error?.message ?? error)}`;
    document.body.append(failure);
}
