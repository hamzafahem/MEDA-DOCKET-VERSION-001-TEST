/* ===== APPLICATION PRINCIPALE - BOOTSTRAP ===== */

// Configuration globale de l'application
const AppConfig = {
    version: '2.0.0',
    autoRefreshInterval: 30000, // 30 secondes
    debounceDelay: 300, // 300ms pour les recherches
    maxRetries: 3,
    retryDelay: 1000
};

// Gestionnaire principal de l'application
const App = {
    // Modules chargés
    modules: new Map(),

    // État d'initialisation
    isInitialized: false,

    // Gestionnaires d'événements globaux
    eventHandlers: new Map(),

    // Initialisation de l'application
    async init() {
        console.log(`🚀 Initialisation de MedAfrica Logistics v${AppConfig.version}`);

        try {
            // Vérifier que tous les modules sont disponibles
            this.checkModuleAvailability();

            // Initialiser les modules dans l'ordre correct
            await this.initializeModules();

            // Configuration des événements globaux
            this.setupGlobalEventListeners();

            // Configuration de la navigation
            this.setupNavigation();

            // Démarrage de l'application
            await this.startApplication();

            this.isInitialized = true;
            console.log('✅ Application initialisée avec succès');

        } catch (error) {
            console.error('❌ Erreur lors de l\'initialisation:', error);
            this.showInitializationError(error);
        }
    },

    // Vérifier la disponibilité des modules
    checkModuleAvailability() {
        const requiredModules = ['Utils', 'API', 'State', 'Dashboard', 'Lookup', 'Filters', 'Dockets', 'Details'];
        const missingModules = [];

        requiredModules.forEach(moduleName => {
            if (!window[moduleName]) {
                missingModules.push(moduleName);
            }
        });

        if (missingModules.length > 0) {
            throw new Error(`Modules manquants: ${missingModules.join(', ')}`);
        }
    },

    // Initialiser les modules
    async initializeModules() {
        const initOrder = [
            'Utils',
            'State',
            'API',
            'Filters',
            'Dashboard',
            'Lookup',
            'Dockets',
            'Details'
        ];

        for (const moduleName of initOrder) {
            try {
                console.log(`📦 Initialisation du module ${moduleName}...`);

                const module = window[moduleName];
                if (module && typeof module.init === 'function') {
                    await module.init();
                    this.modules.set(moduleName, module);
                }

                console.log(`✅ Module ${moduleName} initialisé`);
            } catch (error) {
                console.error(`❌ Erreur initialisation module ${moduleName}:`, error);
                throw new Error(`Échec initialisation module ${moduleName}: ${error.message}`);
            }
        }
    },

    // Configuration des événements globaux
    setupGlobalEventListeners() {
        // Gestion des erreurs globales
        window.addEventListener('error', (event) => {
            console.error('Erreur globale:', event.error);
            Utils.toast('Une erreur inattendue s\'est produite', 'error');
        });

        // Gestion des promesses rejetées
        window.addEventListener('unhandledrejection', (event) => {
            console.error('Promise rejetée:', event.reason);
            Utils.toast('Erreur de traitement', 'error');
        });

        // Gestion de la connectivité
        window.addEventListener('online', () => {
            Utils.toast('Connexion rétablie', 'success');
            this.handleReconnection();
        });

        window.addEventListener('offline', () => {
            Utils.toast('Connexion perdue', 'error');
        });

        // Gestion du redimensionnement
        window.addEventListener('resize', Utils.debounce(() => {
            this.handleResize();
        }, 250));

        // Gestion de la visibilité de la page
        document.addEventListener('visibilitychange', () => {
            if (!document.hidden && this.isInitialized) {
                this.handlePageVisible();
            }
        });

        // Raccourcis clavier
        document.addEventListener('keydown', (event) => {
            this.handleKeyboardShortcuts(event);
        });
    },

    // Configuration de la navigation
    setupNavigation() {
        // Gestionnaire de navigation principal
        document.querySelectorAll('.nav-item').forEach(navItem => {
            navItem.addEventListener('click', () => {
                const section = navItem.dataset.section;
                this.navigateToSection(section);
            });
        });

        // Gestion de l'historique du navigateur
        window.addEventListener('popstate', (event) => {
            if (event.state && event.state.section) {
                this.navigateToSection(event.state.section, false);
            }
        });

        // Navigation initiale
        const initialSection = this.getInitialSection();
        this.navigateToSection(initialSection, false);
    },

    // Obtenir la section initiale
    getInitialSection() {
        // Vérifier l'URL
        const hash = window.location.hash.substring(1);
        const validSections = ['dashboard', 'dockets', 'lookup', 'analytics'];

        if (validSections.includes(hash)) {
            return hash;
        }

        // Section par défaut
        return 'dashboard';
    },

    // Naviguer vers une section
    navigateToSection(sectionName, updateHistory = true) {
        try {
            State.StateManager.switchSection(sectionName);

            // Mettre à jour l'URL
            if (updateHistory) {
                const url = new URL(window.location);
                url.hash = sectionName;
                window.history.pushState({ section: sectionName }, '', url);
            }

            // Déclencher les actions spécifiques à la section
            this.handleSectionChange(sectionName);

        } catch (error) {
            console.error('Erreur navigation:', error);
            Utils.toast('Erreur de navigation', 'error');
        }
    },

    // Gérer les changements de section
    handleSectionChange(sectionName) {
        switch (sectionName) {
            case 'dashboard':
                if (Dashboard && Dashboard.loadStats) {
                    Dashboard.loadStats();
                }
                break;

            case 'dockets':
                if (Dockets && Dockets.loadDockets) {
                    Dockets.loadDockets();
                }
                break;

            case 'lookup':
                if (Lookup && Lookup.cleanup) {
                    Lookup.cleanup();
                }
                break;
        }
    },

    // Démarrer l'application
    async startApplication() {
        try {
            // Charger les données initiales
            await this.loadInitialData();

            // Démarrer les processus en arrière-plan
            this.startBackgroundProcesses();

            // Afficher un message de bienvenue
            this.showWelcomeMessage();

        } catch (error) {
            console.error('Erreur démarrage application:', error);
            Utils.toast('Erreur lors du démarrage', 'error');
        }
    },

    // Charger les données initiales
    async loadInitialData() {
        const promises = [];

        // Charger les statistiques
        if (Dashboard && Dashboard.loadStats) {
            promises.push(Dashboard.loadStats().catch(console.error));
        }

        // Charger les statuts disponibles
        if (Filters && Filters.loadAvailableStatuses) {
            promises.push(Filters.loadAvailableStatuses().catch(console.error));
        }

        await Promise.all(promises);
    },

    // Démarrer les processus en arrière-plan
    startBackgroundProcesses() {
        // Auto-refresh des données
        this.autoRefreshInterval = setInterval(() => {
            if (!document.hidden && this.isInitialized) {
                this.performBackgroundRefresh();
            }
        }, AppConfig.autoRefreshInterval);

        // Nettoyage périodique
        this.cleanupInterval = setInterval(() => {
            this.performCleanup();
        }, 300000); // 5 minutes
    },

    // Rafraîchissement en arrière-plan
    async performBackgroundRefresh() {
        try {
            const currentSection = State.appState.currentSection;

            if (currentSection === 'dashboard' && Dashboard && Dashboard.loadStats) {
                await Dashboard.loadStats();
            }
        } catch (error) {
            console.error('Erreur rafraîchissement automatique:', error);
        }
    },

    // Nettoyage périodique
    performCleanup() {
        // Nettoyer le localStorage si nécessaire
        try {
            const keys = Object.keys(localStorage);
            keys.forEach(key => {
                if (key.startsWith('temp_') || key.startsWith('cache_')) {
                    const item = localStorage.getItem(key);
                    try {
                        const data = JSON.parse(item);
                        if (data.expires && Date.now() > data.expires) {
                            localStorage.removeItem(key);
                        }
                    } catch {
                        // Supprimer les éléments malformés
                        localStorage.removeItem(key);
                    }
                }
            });
        } catch (error) {
            console.warn('Erreur nettoyage localStorage:', error);
        }
    },

    // Afficher le message de bienvenue
    showWelcomeMessage() {
        const isFirstVisit = !localStorage.getItem('hasVisited');

        if (isFirstVisit) {
            setTimeout(() => {
                Utils.toast('Bienvenue dans MedAfrica Logistics !', 'info');
                localStorage.setItem('hasVisited', 'true');
            }, 1000);
        }
    },

    // Gérer la reconnexion
    async handleReconnection() {
        if (this.isInitialized) {
            try {
                await this.loadInitialData();
                Utils.toast('Données synchronisées', 'success');
            } catch (error) {
                console.error('Erreur synchronisation:', error);
            }
        }
    },

    // Gérer le redimensionnement
    handleResize() {
        // Ajuster les éléments responsive si nécessaire
        const isMobile = window.innerWidth < 768;
        document.body.classList.toggle('mobile-view', isMobile);
    },

    // Gérer la visibilité de la page
    handlePageVisible() {
        // Actualiser les données quand la page redevient visible
        if (Date.now() - (this.lastRefresh || 0) > 60000) { // 1 minute
            this.performBackgroundRefresh();
            this.lastRefresh = Date.now();
        }
    },

    // Gérer les raccourcis clavier
    handleKeyboardShortcuts(event) {
        // Ignorer si on est dans un champ de saisie
        if (event.target.tagName === 'INPUT' || event.target.tagName === 'TEXTAREA') {
            return;
        }

        // Ctrl/Cmd + K : Recherche rapide
        if ((event.ctrlKey || event.metaKey) && event.key === 'k') {
            event.preventDefault();
            this.focusSearchInput();
        }

        // Échap : Fermer les modals
        if (event.key === 'Escape') {
            this.closeAllModals();
        }

        // Touches numériques : Navigation rapide
        if (event.key >= '1' && event.key <= '4' && (event.ctrlKey || event.metaKey)) {
            event.preventDefault();
            const sections = ['dashboard', 'dockets', 'lookup', 'analytics'];
            const sectionIndex = parseInt(event.key) - 1;
            if (sections[sectionIndex]) {
                this.navigateToSection(sections[sectionIndex]);
            }
        }
    },

    // Mettre le focus sur la recherche
    focusSearchInput() {
        const searchInput = document.getElementById('search-input');
        if (searchInput) {
            this.navigateToSection('dockets');
            setTimeout(() => searchInput.focus(), 100);
        }
    },

    // Fermer tous les modals
    closeAllModals() {
        const modals = [
            'add-overlay',
            'modal-details',
            'advanced-filters-modal'
        ];

        modals.forEach(modalId => {
            const modal = document.getElementById(modalId);
            if (modal && !modal.classList.contains('hidden')) {
                modal.classList.add('hidden');
            }
        });
    },

    // Afficher une erreur d'initialisation
    showInitializationError(error) {
        const errorHtml = `
            <div class="fixed inset-0 bg-red-50 flex items-center justify-center z-50">
                <div class="bg-white rounded-2xl p-8 shadow-2xl max-w-md mx-4">
                    <div class="text-center">
                        <div class="w-16 h-16 bg-red-100 rounded-full flex items-center justify-center mx-auto mb-4">
                            <i class="fas fa-exclamation-triangle text-2xl text-red-600"></i>
                        </div>
                        <h2 class="text-xl font-bold text-gray-900 mb-2">Erreur d'initialisation</h2>
                        <p class="text-gray-600 mb-4">${error.message}</p>
                        <button onclick="window.location.reload()" class="px-4 py-2 bg-red-600 text-white rounded-lg hover:bg-red-700">
                            Recharger la page
                        </button>
                    </div>
                </div>
            </div>
        `;

        document.body.insertAdjacentHTML('beforeend', errorHtml);
    },

    // Obtenir les informations de diagnostic
    getDiagnosticInfo() {
        return {
            version: AppConfig.version,
            isInitialized: this.isInitialized,
            currentSection: State.appState.currentSection,
            modulesLoaded: Array.from(this.modules.keys()),
            userAgent: navigator.userAgent,
            timestamp: new Date().toISOString()
        };
    },

    // Nettoyer l'application
    cleanup() {
        // Arrêter les intervalles
        if (this.autoRefreshInterval) {
            clearInterval(this.autoRefreshInterval);
        }

        if (this.cleanupInterval) {
            clearInterval(this.cleanupInterval);
        }

        // Nettoyer les modules
        this.modules.forEach((module, name) => {
            if (module && typeof module.cleanup === 'function') {
                try {
                    module.cleanup();
                } catch (error) {
                    console.error(`Erreur nettoyage module ${name}:`, error);
                }
            }
        });

        console.log('🧹 Application nettoyée');
    }
};

// Gestionnaire de démarrage de l'application
document.addEventListener('DOMContentLoaded', async () => {
    try {
        await App.init();
    } catch (error) {
        console.error('Échec initialisation application:', error);
    }
});

// Gestionnaire de fermeture de l'application
window.addEventListener('beforeunload', () => {
    App.cleanup();
});

// Exposer l'application globalement pour le debugging
window.App = App;
window.AppConfig = AppConfig;