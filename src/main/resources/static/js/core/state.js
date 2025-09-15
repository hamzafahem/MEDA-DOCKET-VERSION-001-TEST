/* ===== ÉTAT GLOBAL DE L'APPLICATION ===== */

const appState = {
    // Pagination
    currentPage: 0,
    pageSize: 20,
    totalElements: 0,
    totalPages: 0,

    // Données
    dockets: [],
    availableStatuses: new Set(),

    // Filtres et recherche
    searchQuery: '',
    statusFilter: '',
    dateFrom: '',
    dateTo: '',
    sortField: 'createdAt',
    sortDirection: 'desc',

    // Interface
    editingId: null,
    currentDocketId: null,
    lastStatsUpdate: null,

    // Section active
    currentSection: 'dashboard'
};

/* ===== SYSTÈME DE FILTRES AVANCÉS ===== */

const statusSystem = {
    availableStatuses: [],
    currentFilters: {
        status: '',
        searchTerm: '',
        dateFrom: '',
        dateTo: '',
        weightMin: '',
        weightMax: '',
        fromLocation: '',
        toLocation: '',
        carrier: '',
        validation: ''
    },

    // Filtres actifs affichés
    activeFilters: new Map()
};

/* ===== GESTIONNAIRE D'ÉTAT ===== */

const StateManager = {
    // Mettre à jour l'état
    setState(updates) {
        Object.assign(appState, updates);
        this.notifyStateChange();
    },

    // Réinitialiser la pagination
    resetPagination() {
        this.setState({
            currentPage: 0,
            totalElements: 0,
            totalPages: 0
        });
    },

    // Mettre à jour les filtres
    updateFilters(filters) {
        Object.assign(statusSystem.currentFilters, filters);
        this.updateActiveFilters();
        this.resetPagination();
    },

    // Mettre à jour les filtres actifs
    updateActiveFilters() {
        statusSystem.activeFilters.clear();

        Object.entries(statusSystem.currentFilters).forEach(([key, value]) => {
            if (value && value.toString().trim()) {
                statusSystem.activeFilters.set(key, value);
            }
        });

        this.renderActiveFilters();
    },

    // Effacer tous les filtres
    clearFilters() {
        Object.keys(statusSystem.currentFilters).forEach(key => {
            statusSystem.currentFilters[key] = '';
        });

        statusSystem.activeFilters.clear();
        appState.searchQuery = '';
        appState.statusFilter = '';
        appState.dateFrom = '';
        appState.dateTo = '';

        this.renderActiveFilters();
        this.resetPagination();
    },

    // Rendre les filtres actifs dans l'interface
    renderActiveFilters() {
        const container = document.getElementById('active-filters-container');
        const list = document.getElementById('active-filters-list');

        if (!container || !list) return;

        if (statusSystem.activeFilters.size === 0) {
            container.classList.add('hidden');
            return;
        }

        container.classList.remove('hidden');
        list.innerHTML = '';

        statusSystem.activeFilters.forEach((value, key) => {
            const chip = document.createElement('div');
            chip.className = 'filter-chip flex items-center gap-2 bg-blue-100 text-blue-800 px-3 py-1 rounded-full text-sm';

            const label = this.getFilterLabel(key);
            chip.innerHTML = `
                <span>${label}: ${value}</span>
                <button class="hover:bg-blue-200 rounded-full p-1" onclick="StateManager.removeFilter('${key}')">
                    <i class="fas fa-times text-xs"></i>
                </button>
            `;

            list.appendChild(chip);
        });
    },

    // Supprimer un filtre spécifique
    removeFilter(key) {
        statusSystem.currentFilters[key] = '';
        statusSystem.activeFilters.delete(key);

        // Mettre à jour les champs correspondants
        const fieldMap = {
            status: 'status-filter',
            searchTerm: 'search-input',
            dateFrom: 'date-from',
            dateTo: 'date-to',
            weightMin: 'weight-min',
            weightMax: 'weight-max',
            fromLocation: 'from-location-filter',
            toLocation: 'to-location-filter',
            carrier: 'carrier-filter',
            validation: 'validation-filter'
        };

        const fieldId = fieldMap[key];
        if (fieldId) {
            const field = document.getElementById(fieldId);
            if (field) field.value = '';
        }

        this.renderActiveFilters();
        this.notifyFilterChange();
    },

    // Obtenir le libellé d'un filtre
    getFilterLabel(key) {
        const labels = {
            status: 'Statut',
            searchTerm: 'Recherche',
            dateFrom: 'Date début',
            dateTo: 'Date fin',
            weightMin: 'Poids min',
            weightMax: 'Poids max',
            fromLocation: 'Départ',
            toLocation: 'Destination',
            carrier: 'Transporteur',
            validation: 'Validation'
        };
        return labels[key] || key;
    },

    // Notifier les changements d'état
    notifyStateChange() {
        // Émettre un événement personnalisé
        window.dispatchEvent(new CustomEvent('stateChanged', {
            detail: { state: appState }
        }));
    },

    // Notifier les changements de filtres
    notifyFilterChange() {
        window.dispatchEvent(new CustomEvent('filtersChanged', {
            detail: { filters: statusSystem.currentFilters }
        }));
    },

    // Obtenir les paramètres de requête actuels
    getQueryParams() {
        return {
            page: appState.currentPage,
            size: appState.pageSize,
            sort: `${appState.sortField},${appState.sortDirection}`,
            query: appState.searchQuery,
            status: appState.statusFilter,
            dateFrom: appState.dateFrom,
            dateTo: appState.dateTo
        };
    },

    // Changer de section
    switchSection(sectionName) {
        // Masquer toutes les sections
        document.querySelectorAll('.section-content').forEach(section => {
            section.classList.add('hidden');
        });

        // Désactiver tous les éléments de navigation
        document.querySelectorAll('.nav-item').forEach(item => {
            item.classList.remove('active');
        });

        // Afficher la section demandée
        const targetSection = document.getElementById(`section-${sectionName}`);
        if (targetSection) {
            targetSection.classList.remove('hidden');
        }

        // Activer l'élément de navigation correspondant
        const navItem = document.querySelector(`[data-section="${sectionName}"]`);
        if (navItem) {
            navItem.classList.add('active');
        }

        // Mettre à jour l'état
        this.setState({ currentSection: sectionName });

        // Émettre un événement de changement de section
        window.dispatchEvent(new CustomEvent('sectionChanged', {
            detail: { section: sectionName }
        }));
    },

    // Mettre à jour les statistiques
    updateStats(stats) {
        const elements = {
            'stat-total': stats.totalDockets,
            'stat-shipped': stats.shippedDockets,
            'stat-arrived': stats.arrivedDockets,
            'stat-transfer': stats.transferDockets,
            'stat-cleared': stats.clearedDockets,
            'stat-delivered': stats.deliveredDockets
        };

        Object.entries(elements).forEach(([id, value]) => {
            const element = document.getElementById(id);
            if (element) {
                const oldValue = parseInt(element.textContent) || 0;
                Utils.animateStatChange(id, value ?? '0', oldValue);
            }
        });

        // Mettre à jour le timestamp
        if (stats.lastUpdate || stats.timestamp) {
            const date = typeof stats.lastUpdate === 'number'
                ? new Date(stats.lastUpdate)
                : new Date(stats.lastUpdate || stats.timestamp);

            const lastUpdateElement = document.getElementById('last-update');
            if (lastUpdateElement) {
                lastUpdateElement.textContent = `Dernière mise à jour: ${date.toLocaleString('fr-FR', {
                    year: 'numeric', month: '2-digit', day: '2-digit',
                    hour: '2-digit', minute: '2-digit', second: '2-digit'
                })}`;
            }

            appState.lastStatsUpdate = date;
        } else {
            Utils.updateLastRefreshTime();
        }
    }
};

/* ===== GESTION DES ÉVÉNEMENTS D'ÉTAT ===== */

// Écouter les changements d'état
window.addEventListener('stateChanged', (event) => {
    const { state } = event.detail;
    console.log('État mis à jour:', state);
});

// Écouter les changements de filtres
window.addEventListener('filtersChanged', (event) => {
    const { filters } = event.detail;
    console.log('Filtres mis à jour:', filters);
});

// Écouter les changements de section
window.addEventListener('sectionChanged', (event) => {
    const { section } = event.detail;
    console.log('Section changée:', section);
});

/* ===== EXPORT GLOBAL ===== */

window.State = {
    appState,
    statusSystem,
    StateManager
};