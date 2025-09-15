/* ===== UTILITAIRES GLOBAUX ===== */

// Gestion du loading
const showLoading = () => document.getElementById('loading-overlay').classList.remove('hidden');
const hideLoading = () => document.getElementById('loading-overlay').classList.add('hidden');

// Système de notifications toast
// ✅ AMÉLIORATION: Toast avec support pour les actions
function toast(message, type = 'success', options = {}) {
    const container = document.getElementById('toast-container') || createToastContainer();
    const toastId = 'toast-' + Date.now();

    const bgColors = {
        success: 'bg-green-600',
        error: 'bg-red-600',
        warning: 'bg-yellow-600',
        info: 'bg-blue-600'
    };

    const icons = {
        success: 'fas fa-check-circle',
        error: 'fas fa-exclamation-circle',
        warning: 'fas fa-exclamation-triangle',
        info: 'fas fa-info-circle'
    };

    const div = document.createElement('div');
    div.id = toastId;
    div.className = `glass rounded-lg px-4 py-3 text-white shadow-xl ${bgColors[type] || bgColors.info} transform transition-all duration-300 translate-x-full opacity-0`;

    div.innerHTML = `
        <div class="flex items-center gap-3">
            <i class="${icons[type] || icons.info}"></i>
            <span class="flex-1">${message}</span>
            ${options.action ? `<button class="toast-action ml-2 px-2 py-1 bg-white/20 rounded text-sm hover:bg-white/30">${options.action}</button>` : ''}
            <button class="toast-close ml-2 hover:bg-white/20 rounded p-1">
                <i class="fas fa-times text-sm"></i>
            </button>
        </div>
    `;

    container.appendChild(div);

    // Animation d'entrée
    setTimeout(() => {
        div.style.transform = 'translateX(0)';
        div.style.opacity = '1';
    }, 10);

    // ✅ Événements
    const closeBtn = div.querySelector('.toast-close');
    closeBtn.addEventListener('click', () => removeToast(toastId));

    if (options.actionCallback) {
        const actionBtn = div.querySelector('.toast-action');
        if (actionBtn) {
            actionBtn.addEventListener('click', options.actionCallback);
        }
    }

    // Auto-suppression
    const duration = options.duration || (type === 'error' ? 5000 : 3000);
    setTimeout(() => removeToast(toastId), duration);

    return toastId;
}

// ✅ FONCTION HELPER: Créer le container de toast
function createToastContainer() {
    const container = document.createElement('div');
    container.id = 'toast-container';
    container.className = 'fixed bottom-6 right-6 z-50 space-y-2';
    document.body.appendChild(container);
    return container;
}

// ✅ FONCTION HELPER: Supprimer un toast
function removeToast(toastId) {
    const toast = document.getElementById(toastId);
    if (toast) {
        toast.style.opacity = '0';
        toast.style.transform = 'translateX(100%)';
        setTimeout(() => {
            if (toast.parentNode) {
                toast.parentNode.removeChild(toast);
            }
        }, 300);
    }
}

// ✅ AMÉLIORATION: Debug logger pour développement
function debugLog(message, data = null) {
    if (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1') {
        if (data) {
            console.log(`🐛 ${message}:`, data);
        } else {
            console.log(`🐛 ${message}`);
        }
    }
}

// ✅ FONCTION UTILITAIRE: Retry automatique pour les appels API
async function retryOperation(operation, maxRetries = 3, delay = 1000) {
    for (let i = 0; i < maxRetries; i++) {
        try {
            return await operation();
        } catch (error) {
            console.log(`Tentative ${i + 1}/${maxRetries} échouée:`, error.message);

            if (i === maxRetries - 1) throw error;

            // Délai exponentiel
            await new Promise(resolve => setTimeout(resolve, delay * Math.pow(2, i)));
        }
    }
}
// Formatage des dates
const formatDate = (dateString) => {
    if (!dateString) return '-';
    const date = new Date(dateString);
    return date.toLocaleString('fr-FR', {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit'
    });
};

// Classes CSS pour les statuts
const statusClass = (status) => {
    const s = (status || '').toLowerCase();
    if (s.includes('ship')) return 'status-shipped';
    if (s.includes('livr') || s.includes('deliver')) return 'status-delivered';
    if (s.includes('cancel')) return 'status-cancelled';
    if (s.includes('arrived')) return 'status-arrived';
    if (s.includes('cleared')) return 'status-cleared';
    if (s.includes('transfer')) return 'status-transfer';
    return 'status-pending';
};

// Conversion date pour LocalDateTime Spring (sans Z)
function toLocalIsoNoZ(date) {
    const pad = (n) => String(n).padStart(2, '0');
    const y = date.getFullYear();
    const m = pad(date.getMonth() + 1);
    const d = pad(date.getDate());
    const hh = pad(date.getHours());
    const mm = pad(date.getMinutes());
    const ss = pad(date.getSeconds());
    return `${y}-${m}-${d}T${hh}:${mm}:${ss}`;
}

// Validation des numéros de dossier
// ✅ CORRECTION: Validation améliorée des numéros de dossier
function validateDocketNumber(docketNumber) {
    if (!docketNumber) return false;

    const cleaned = docketNumber.toString().trim();
    console.log('Validation docket number:', cleaned);

    // Formats acceptés (plus flexible)
    const patterns = [
        /^[0-9]{3}-[0-9]{6,8}$/,        // Format standard: 235-123456
        /^DCK[0-9]{6,8}$/,              // Format DCK: DCK000100
        /^[A-Z]{2,4}[0-9]{6,8}$/,       // Format général: ABC123456
        /^[0-9]{8,12}$/,                // Numérique pur: 12345678
        /^[A-Z0-9]{6,15}$/              // Alphanumérique: ABC123DEF
    ];

    const isValid = patterns.some(pattern => {
        const matches = pattern.test(cleaned);
        if (matches) console.log('Matched pattern:', pattern);
        return matches;
    });

    console.log('Validation result:', isValid);
    return isValid;
}
// Debounce pour les recherches
function debounce(func, wait) {
    let timeout;
    return function executedFunction(...args) {
        const later = () => {
            clearTimeout(timeout);
            func(...args);
        };
        clearTimeout(timeout);
        timeout = setTimeout(later, wait);
    };
}

// ✅ AMÉLIORATION: Animation des statistiques plus fluide
function animateStatChange(elementId, newValue, oldValue = 0) {
    const element = document.getElementById(elementId);
    if (!element) {
        console.warn('Élément statistique introuvable:', elementId);
        return;
    }

    const numericNew = parseInt(newValue) || 0;
    const numericOld = parseInt(oldValue) || 0;

    // ✅ Animation pour les changements significatifs
    if (Math.abs(numericNew - numericOld) > 0) {
        element.style.transition = 'all 0.3s ease';
        element.style.transform = 'scale(1.05)';
        element.style.color = numericNew > numericOld ? '#10b981' : '#ef4444';

        setTimeout(() => {
            element.style.transform = 'scale(1)';
            element.style.color = '';
        }, 300);
    }

    // ✅ Animation du compteur pour les grandes valeurs
    if (numericNew > 10 && Math.abs(numericNew - numericOld) > 5) {
        animateCounter(element, numericOld, numericNew, 500);
    } else {
        element.textContent = newValue;
    }
}
// ✅ NOUVELLE FONCTION: Animation de compteur
function animateCounter(element, start, end, duration) {
    const startTime = performance.now();
    const range = end - start;

    function updateCounter(currentTime) {
        const elapsed = currentTime - startTime;
        const progress = Math.min(elapsed / duration, 1);

        // Easing function (ease-out)
        const easeProgress = 1 - Math.pow(1 - progress, 3);
        const currentValue = Math.floor(start + (range * easeProgress));

        element.textContent = currentValue;

        if (progress < 1) {
            requestAnimationFrame(updateCounter);
        } else {
            element.textContent = end;
        }
    }

    requestAnimationFrame(updateCounter);
}


// Mise à jour du timestamp de rafraîchissement
function updateLastRefreshTime() {
    const now = new Date();
    const lastUpdateElement = document.getElementById('last-update');
    if (lastUpdateElement) {
        lastUpdateElement.textContent = `Dernière mise à jour: ${now.toLocaleString('fr-FR', {
            year: 'numeric', month: '2-digit', day: '2-digit',
            hour: '2-digit', minute: '2-digit', second: '2-digit'
        })}`;
    }
}

// Gestion des erreurs globales

// ✅ AMÉLIORATION: Gestion d'erreur plus détaillée
function handleError(error, context = '') {
    console.group('🔴 Erreur détaillée');
    console.error(`Contexte: ${context}`);
    console.error('Error object:', error);
    console.error('Stack trace:', error.stack);
    console.groupEnd();

    let message = 'Une erreur est survenue';

    if (typeof error === 'string') {
        message = error;
    } else if (error.message) {
        const msg = error.message.toLowerCase();

        if (msg.includes('404') || msg.includes('not found') || msg.includes('introuvable')) {
            message = 'Ressource non trouvée';
        } else if (msg.includes('400') || msg.includes('bad request')) {
            message = 'Données invalides';
        } else if (msg.includes('500') || msg.includes('server error')) {
            message = 'Erreur serveur temporaire';
        } else if (msg.includes('403') || msg.includes('forbidden')) {
            message = 'Accès non autorisé';
        } else if (msg.includes('network') || msg.includes('fetch') || msg.includes('connexion')) {
            message = 'Problème de connexion réseau';
        } else if (msg.includes('timeout')) {
            message = 'Délai d\'attente dépassé';
        } else {
            message = error.message;
        }
    }

    // ✅ Ajouter le contexte au message si pertinent
    if (context && !message.includes(context)) {
        message = `Erreur ${context}: ${message}`;
    }

    toast(message, 'error');

    // ✅ Log pour debugging en développement
    if (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1') {
        console.warn('Mode développement - Affichage erreur complète:', error);
    }
}

// Nettoyage des chaînes de caractères
function sanitizeString(str) {
    if (!str) return '';
    return str.toString().trim().replace(/[<>]/g, '');
}

// Validation des emails
function isValidEmail(email) {
    const pattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    return pattern.test(email);
}

// Formatage des tailles de fichiers
function formatFileSize(bytes) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
}

// Génération d'ID uniques
function generateId() {
    return Date.now().toString(36) + Math.random().toString(36).substr(2);
}

// Copie dans le presse-papiers
async function copyToClipboard(text) {
    try {
        await navigator.clipboard.writeText(text);
        toast('Copié dans le presse-papiers', 'success');
    } catch (err) {
        console.error('Erreur copie:', err);
        toast('Erreur lors de la copie', 'error');
    }
}

// Export des fonctions pour utilisation globale
window.Utils = {
    showLoading,
    hideLoading,
    toast,
    formatDate,
    statusClass,
    toLocalIsoNoZ,
    validateDocketNumber,
    debounce,
    animateStatChange,
    updateLastRefreshTime,
    handleError,
    sanitizeString,
    isValidEmail,
    formatFileSize,
    generateId,
    copyToClipboard
};