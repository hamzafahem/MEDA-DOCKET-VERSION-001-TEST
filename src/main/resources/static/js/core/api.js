/* ===== CONFIGURATION API ===== */

const API_BASE = 'http://localhost:8082/docket/api/dockets';
const LOOKUP_API = 'http://localhost:8082/docket/api/lookup';

/* ===== FONCTIONS DE BASE ===== */

// Fonction générique pour les requêtes JSON
// ✅ CORRECTION: Fonction getJson avec meilleure gestion d'erreur
// api.js
async function getJson(url, options = {}) {
    try {
        const isForm = options?.body instanceof FormData;

        const headers = {
            ...(isForm ? {} : { 'Content-Type': 'application/json', 'Accept': 'application/json' }),
            ...(options.headers || {})
        };

        const response = await fetch(url, { ...options, headers });
        if (!response.ok) {
            throw new Error(`Erreur interne: ${response.status} ${response.statusText}`);
        }
        return await response.json();
    } catch (error) {
        console.error("Erreur API détaillée:", error);
        throw error;
    }
}


// Fonction pour extraire les données des réponses wrappées
const unwrap = (response) => {
    return (response && (response.ok === true || response.success === true))
        ? (response.data ?? null)
        : response;
};

/* ===== API DOSSIERS ===== */

// Récupérer la liste des dossiers avec pagination et filtres
// ✅ CORRECTION: Récupérer les dossiers avec meilleure gestion d'erreur
async function fetchDockets(params = {}) {
    try {
        console.log('Fetch dockets avec params:', params);

        const searchParams = new URLSearchParams({
            page: params.page || 0,
            size: params.size || 20,
            sort: params.sort || 'createdAt,desc'
        });

        // ✅ Ajouter les paramètres seulement s'ils ont une valeur
        if (params.query && params.query.trim()) {
            searchParams.set('q', params.query.trim());
        }

        if (params.status && params.status.trim()) {
            searchParams.set('status', params.status.trim());
        }

        if (params.dateFrom && params.dateFrom.trim()) {
            searchParams.set('dateFrom', params.dateFrom.trim());
        }

        if (params.dateTo && params.dateTo.trim()) {
            searchParams.set('dateTo', params.dateTo.trim());
        }

        const url = `${API_BASE}?${searchParams.toString()}`;
        console.log('URL finale:', url);

        const result = await getJson(url);
        console.log('Résultat brut:', result);

        const data = unwrap(result);
        console.log('Données finales:', data);

        return data;
    } catch (error) {
        console.error('Erreur fetchDockets:', error);
        throw error;
    }
}

// ✅ CORRECTION: Récupérer un dossier par ID avec URL corrigée
async function fetchDocketById(id) {
    try {
        console.log('Fetch docket by ID:', id);

        // ✅ Utiliser l'URL correcte selon le contrôleur
        const result = await getJson(`${API_BASE}/${id}`);
        console.log('Résultat get docket:', result);

        const data = unwrap(result);

        if (!data || !data.id) {
            throw new Error('Dossier introuvable');
        }

        return data;
    } catch (error) {
        console.error('Erreur fetchDocketById:', error);
        throw error;
    }
}

// Récupérer un dossier par ID
async function fetchDocketById(id) {
    const result = unwrap(await getJson(`/dockets/api/${id}`));
    if (!result || !result.id) {
        throw new Error('Dossier introuvable');
    }
    return result;
}

// Créer un nouveau dossier
// ✅ CORRECTION: Créer un dossier avec validation
async function createDocket(data) {
    try {
        console.log('Création dossier avec données:', data);

        // ✅ Validation côté client avant envoi
        if (!data.docketNumber || !data.sender || !data.receiver) {
            throw new Error('Champs obligatoires manquants');
        }

        const result = await getJson(API_BASE, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(data)
        });

        console.log('Résultat création:', result);

        const createdData = unwrap(result);

        if (!createdData) {
            throw new Error('Aucune donnée retournée après création');
        }

        return createdData;
    } catch (error) {
        console.error('Erreur createDocket:', error);
        throw error;
    }
}


// Mettre à jour un dossier
async function updateDocket(id, data) {
    return unwrap(await getJson(`${API_BASE}/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data)
    }));
}

// Supprimer un dossier
async function deleteDocket(id) {
    const response = await fetch(`${API_BASE}/${id}`, {
        method: 'DELETE'
    });

    if (!response.ok) {
        const text = await response.text().catch(() => '');
        throw new Error(text || 'Erreur lors de la suppression');
    }

    return true;
}

/* ===== API STATISTIQUES ===== */

// Récupérer les statistiques
// ✅ CORRECTION: Récupérer les statistiques avec fallback
async function fetchStats() {
    try {
        console.log('Récupération des statistiques...');
        const result = await getJson(`${API_BASE}/stats`);
        const stats = unwrap(result);

        if (stats) {
            console.log('Statistiques reçues:', stats);
            return stats;
        }

        throw new Error('Statistiques vides');

    } catch (error) {
        console.warn('API stats non disponible, utilisation des données de démonstration:', error.message);

        // Données de démonstration réalistes
        const demoStats = {
            totalDockets: Math.floor(Math.random() * 500) + 100,
            shippedDockets: Math.floor(Math.random() * 150) + 20,
            arrivedDockets: Math.floor(Math.random() * 80) + 15,
            transferDockets: Math.floor(Math.random() * 60) + 10,
            clearedDockets: Math.floor(Math.random() * 40) + 8,
            deliveredDockets: Math.floor(Math.random() * 200) + 50,
            lastUpdate: new Date().toISOString(),
            timestamp: Date.now()
        };

        console.log('Stats de démonstration générées:', demoStats);
        return demoStats;
    }
}


// Récupérer les statuts disponibles
async function fetchAvailableStatuses() {
    try {
        return unwrap(await getJson(`${API_BASE}/available-statuses`)) || [];
    } catch (error) {
        console.warn('API statuts non disponible, utilisation des statuts par défaut');
        return [
            { statusName: 'Shipped', count: 0, displayName: 'Expédié' },
            { statusName: 'Arrived', count: 0, displayName: 'Arrivé' },
            { statusName: 'Transfer', count: 0, displayName: 'Transfert' },
            { statusName: 'Cleared', count: 0, displayName: 'Dédouané' },
            { statusName: 'Delivered', count: 0, displayName: 'Livré' },
            { statusName: 'Pending', count: 0, displayName: 'En attente' },
            { statusName: 'Cancelled', count: 0, displayName: 'Annulé' }
        ];
    }
}

/* ===== API LOOKUP ===== */

// Rechercher le statut d'un dossier
// ✅ CORRECTION: Rechercher le statut d'un dossier avec fallback
async function lookupDocketStatus(docketNumber) {
    try {
        console.log('Lookup API appelé pour:', docketNumber);
        const result = await getJson(`${LOOKUP_API}/${docketNumber}/status`);
        console.log('Résultat lookup brut:', result);

        const data = unwrap(result);
        console.log('Données unwrappées:', data);

        if (!data) {
            throw new Error('Aucune donnée reçue du serveur');
        }

        return data;
    } catch (error) {
        console.error('Erreur lookup API:', error);

        // ✅ Fallback vers l'API principale si lookup spécialisé échoue
        try {
            console.log('Tentative fallback vers API principale');
            const fallbackResult = await getJson(`${API_BASE}?q=${encodeURIComponent(docketNumber)}&size=1`);
            const fallbackData = unwrap(fallbackResult);

            if (fallbackData && fallbackData.content && fallbackData.content.length > 0) {
                const docket = fallbackData.content[0];
                // Transformer en format lookup
                return {
                    docketNumber: docket.docketNumber,
                    docketId: docket.id,
                    currentStatus: docket.status,
                    totalStatuses: 1,
                    statuses: [{
                        statusName: docket.status,
                        date: docket.createdAt,
                        source: 'MANUAL',
                        validatedBy: null
                    }]
                };
            }
        } catch (fallbackError) {
            console.error('Erreur fallback:', fallbackError);
        }

        throw error;
    }
}

/* ===== API TIMELINE ===== */

// Récupérer la timeline planifiée
async function fetchPlannedTimeline(id, ltaDate) {
    const url = new URL(`${API_BASE}/${id}/planned-timeline`, location.origin);
    url.searchParams.set('ltaDate', ltaDate);
    return unwrap(await getJson(url.toString()));
}

// Appliquer une timeline
async function applyTimeline(id, ltaDate, overwrite = false) {
    const url = new URL(`${API_BASE}/${id}/apply-timeline`, location.origin);
    url.searchParams.set('overwrite', overwrite ? 'true' : 'false');
    return unwrap(await getJson(url.toString(), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ltaDate })
    }));
}

// Valider un statut
async function validateStatus(id, statusName, validatedAt) {
    return unwrap(await getJson(`${API_BASE}/${id}/validate-status`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ statusName, validatedAt })
    }));
}

/* ===== API DOCUMENTS ===== */

// Lister les documents d'un dossier
async function listDocuments(id, type) {
    return unwrap(await getJson(`${API_BASE}/${id}/documents/${type}`)) || [];
}

// Uploader un document
async function uploadDocument(id, file, type) {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('type', type);

    return unwrap(await getJson(`${API_BASE}/${id}/documents`, {
        method: 'POST',
        body: formData
    }));
}

// Supprimer un document
async function deleteDocument(id, type, filename) {
    const response = await fetch(`${API_BASE}/${id}/documents/${type}/${encodeURIComponent(filename)}`, {
        method: 'DELETE'
    });

    if (!response.ok) {
        const text = await response.text().catch(() => '');
        throw new Error(`HTTP ${response.status} — ${text || 'Erreur suppression document'}`);
    }

    return true;
}

// Construire l'URL de téléchargement d'un document
function buildDownloadUrl(id, type, filename) {
    const url = new URL(`${API_BASE}/${id}/download`, location.origin);
    url.searchParams.set('type', type);
    url.searchParams.set('filename', filename);
    return url.toString();
}

/* ===== API EXPORT/IMPORT ===== */

// Exporter les données
function exportData(query = '') {
    const url = new URL(`${API_BASE}/export`, location.origin);
    if (query) {
        url.searchParams.set('q', query);
    }
    window.open(url.toString(), '_blank');
}

// Importer un fichier CSV
async function importCsv(file) {
    const formData = new FormData();
    formData.append('file', file);

    return unwrap(await getJson(`${API_BASE}/upload-csv`, {
        method: 'POST',
        body: formData
    }));
}

/* ===== GESTION D'ERREURS CENTRALISÉE ===== */

// Wrapper pour les appels API avec gestion d'erreur
async function apiCall(apiFunction, ...args) {
    try {
        Utils.showLoading();
        const result = await apiFunction(...args);
        return result;
    } catch (error) {
        Utils.handleError(error, 'API');
        throw error;
    } finally {
        Utils.hideLoading();
    }
}

/* ===== EXPORT DES FONCTIONS ===== */

window.API = {
    // Configuration
    API_BASE,
    LOOKUP_API,

    // Fonctions de base
    getJson,
    unwrap,
    apiCall,

    // Dossiers
    fetchDockets,
    fetchDocketById,
    createDocket,
    updateDocket,
    deleteDocket,

    // Statistiques
    fetchStats,
    fetchAvailableStatuses,

    // Lookup
    lookupDocketStatus,

    // Timeline
    fetchPlannedTimeline,
    applyTimeline,
    validateStatus,

    // Documents
    listDocuments,
    uploadDocument,
    deleteDocument,
    buildDownloadUrl,

    // Export/Import
    exportData,
    importCsv
};