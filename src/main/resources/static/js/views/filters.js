/* ===== MODULE FILTRES ===== */

const Filters = {
    // Initialisation du module
    init() {
        this.createAdvancedFiltersModal();
        this.setupEventListeners();
        this.loadAvailableStatuses();
    },

    // Créer le modal des filtres avancés
    createAdvancedFiltersModal() {
        const modal = document.getElementById('advanced-filters-modal');
        if (!modal) return;

        modal.innerHTML = `
            <div class="flex items-center justify-center min-h-screen p-4">
                <div class="glass rounded-2xl w-full max-w-4xl">
                    <div class="p-6 border-b border-gray-200 flex items-center justify-between">
                        <h3 class="text-xl font-bold text-gray-900">Filtres Avancés</h3>
                        <button id="btn-close-advanced-filters" class="text-gray-400 hover:text-gray-600">
                            <i class="fas fa-times text-xl"></i>
                        </button>
                    </div>

                    <div class="p-6">
                        <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-2">Période</label>
                                <div class="flex gap-2">
                                    <input type="date" id="advanced-date-from" class="flex-1 px-3 py-2 border border-gray-200 rounded-lg">
                                    <input type="date" id="advanced-date-to" class="flex-1 px-3 py-2 border border-gray-200 rounded-lg">
                                </div>
                            </div>

                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-2">Poids (kg)</label>
                                <div class="flex gap-2">
                                    <input type="number" id="weight-min" placeholder="Min" class="flex-1 px-3 py-2 border border-gray-200 rounded-lg">
                                    <input type="number" id="weight-max" placeholder="Max" class="flex-1 px-3 py-2 border border-gray-200 rounded-lg">
                                </div>
                            </div>

                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-2">Lieu de départ</label>
                                <input type="text" id="from-location-filter" class="w-full px-3 py-2 border border-gray-200 rounded-lg" placeholder="Casablanca">
                            </div>

                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-2">Destination</label>
                                <input type="text" id="to-location-filter" class="w-full px-3 py-2 border border-gray-200 rounded-lg" placeholder="Paris">
                            </div>

                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-2">Transporteur</label>
                                <input type="text" id="carrier-filter" class="w-full px-3 py-2 border border-gray-200 rounded-lg" placeholder="Royal Air Maroc">
                            </div>

                            <div>
                                <label class="block text-sm font-medium text-gray-700 mb-2">Validation</label>
                                <select id="validation-filter" class="w-full px-3 py-2 border border-gray-200 rounded-lg">
                                    <option value="">Tous</option>
                                    <option value="validated">Validés</option>
                                    <option value="pending">En attente</option>
                                </select>
                            </div>
                        </div>

                        <div class="flex justify-between gap-4 mt-6">
                            <button id="btn-reset-advanced-filters" class="px-4 py-2 rounded-lg border border-gray-200 text-gray-700 hover:bg-gray-50">
                                Réinitialiser
                            </button>
                            <div class="flex gap-2">
                                <button id="btn-cancel-advanced-filters" class="px-4 py-2 rounded-lg border border-gray-200 text-gray-700 hover:bg-gray-50">
                                    Annuler
                                </button>
                                <button id="btn-apply-advanced-filters" class="px-4 py-2 rounded-lg bg-orange-600 text-white hover:bg-orange-700">
                                    Appliquer
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        `;
    },

    // Configuration des événements
    setupEventListeners() {
        this.setupBasicFilters();
        this.setupAdvancedFilters();
        this.setupSearchFilters();
    },

    // Filtres de base
    // Filtres de base
    setupBasicFilters() {
        // Filtre de statut
        const statusFilter = document.getElementById('status-filter');
        if (statusFilter) {
            // ✅ CORRECTION: Supprimer les anciens event listeners
            statusFilter.removeEventListener('change', this.statusChangeHandler);

            // ✅ Créer une fonction de handler réutilisable
            this.statusChangeHandler = (e) => {
                console.log('Changement statut:', e.target.value);
                State.appState.statusFilter = e.target.value;
                State.StateManager.resetPagination();
                this.notifyFilterChange();
            };

            statusFilter.addEventListener('change', this.statusChangeHandler);
        }

        // Filtres de date avec correction
        const dateFrom = document.getElementById('date-from');
        const dateTo = document.getElementById('date-to');

        if (dateFrom) {
            dateFrom.removeEventListener('change', this.dateFromHandler);
            this.dateFromHandler = (e) => {
                console.log('Date début:', e.target.value);
                State.appState.dateFrom = e.target.value;
                State.StateManager.resetPagination();
                this.notifyFilterChange();
            };
            dateFrom.addEventListener('change', this.dateFromHandler);
        }

        if (dateTo) {
            dateTo.removeEventListener('change', this.dateToHandler);
            this.dateToHandler = (e) => {
                console.log('Date fin:', e.target.value);
                State.appState.dateTo = e.target.value;
                State.StateManager.resetPagination();
                this.notifyFilterChange();
            };
            dateTo.addEventListener('change', this.dateToHandler);
        }

        // ✅ CORRECTION: Autres boutons avec vérification
        const clearButton = document.getElementById('btn-clear-filters');
        if (clearButton) {
            clearButton.addEventListener('click', () => {
                console.log('Effacement des filtres');
                this.clearAllFilters();
            });
        }

        const refreshButton = document.getElementById('btn-refresh');
        if (refreshButton) {
            refreshButton.addEventListener('click', () => {
                console.log('Actualisation des données');
                this.refreshData();
            });
        }

        const advancedButton = document.getElementById('btn-advanced-filters');
        if (advancedButton) {
            advancedButton.addEventListener('click', () => {
                console.log('Ouverture filtres avancés');
                this.openAdvancedFilters();
            });
        }
    },

    // Filtres de recherche
    setupSearchFilters() {
        const searchInput = document.getElementById('search-input');
        if (!searchInput) return;

        // Debounce pour éviter trop de requêtes
        const debouncedSearch = Utils.debounce((query) => {
            State.appState.searchQuery = query;
            State.StateManager.resetPagination();
            this.notifyFilterChange();
        }, 300);

        searchInput.addEventListener('input', (e) => {
            const query = e.target.value.trim();
            debouncedSearch(query);
        });

        // Auto-suggestions
        searchInput.addEventListener('focus', () => {
            this.showSearchSuggestions();
        });

        searchInput.addEventListener('blur', () => {
            // Délai pour permettre le clic sur les suggestions
            setTimeout(() => {
                this.hideSearchSuggestions();
            }, 200);
        });
    },

    // Filtres avancés
    setupAdvancedFilters() {
        const modal = document.getElementById('advanced-filters-modal');
        if (!modal) return;

        // Boutons de contrôle
        const closeButton = modal.querySelector('#btn-close-advanced-filters');
        const cancelButton = modal.querySelector('#btn-cancel-advanced-filters');
        const resetButton = modal.querySelector('#btn-reset-advanced-filters');
        const applyButton = modal.querySelector('#btn-apply-advanced-filters');

        [closeButton, cancelButton].forEach(button => {
            if (button) {
                button.addEventListener('click', () => {
                    this.closeAdvancedFilters();
                });
            }
        });

        if (resetButton) {
            resetButton.addEventListener('click', () => {
                this.resetAdvancedFilters();
            });
        }

        if (applyButton) {
            applyButton.addEventListener('click', () => {
                this.applyAdvancedFilters();
            });
        }

        // Fermer avec Escape
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && !modal.classList.contains('hidden')) {
                this.closeAdvancedFilters();
            }
        });
    },

    // Charger les statuts disponibles
    async loadAvailableStatuses() {
        try {
            const statuses = await API.fetchAvailableStatuses();
            this.renderStatusFilter(statuses);
            State.statusSystem.availableStatuses = statuses;
        } catch (error) {
            console.error('Erreur chargement statuts:', error);
            // Fallback avec statuts par défaut
            const fallbackStatuses = [
                { statusName: 'Shipped', count: 0, displayName: 'Shipped' },
                { statusName: 'Arrived', count: 0, displayName: 'Arrivé' },
                { statusName: 'Transfer', count: 0, displayName: 'Transfert' },
                { statusName: 'Cleared', count: 0, displayName: 'Dédouané' },
                { statusName: 'Delivered', count: 0, displayName: 'Livré' },

            ];
            this.renderStatusFilter(fallbackStatuses);
        }
    },

    // Rendre le filtre de statut
    renderStatusFilter(statuses) {
        const filterElement = document.getElementById('status-filter');
        if (!filterElement) return;

        // Sauvegarder la valeur actuelle
        const currentValue = filterElement.value;

        filterElement.innerHTML = '<option value="">Tous les statuts</option>';

        statuses.forEach(status => {
            const option = document.createElement('option');
            option.value = status.statusName;
            option.textContent = `${status.displayName || status.statusName} (${status.count || 0})`;
            filterElement.appendChild(option);
        });

        // Restaurer la valeur
        filterElement.value = currentValue;
    },

    // Suggestions de recherche
    showSearchSuggestions() {
        const suggestions = document.getElementById('search-suggestions');
        if (!suggestions) return;

        // Suggestions basées sur les dossiers récents ou populaires
        const recentSearches = this.getRecentSearches();

        if (recentSearches.length === 0) return;

        suggestions.innerHTML = recentSearches.map(search => `
            <div class="suggestion-item px-4 py-2 cursor-pointer hover:bg-gray-50" data-suggestion="${search}">
                <i class="fas fa-search text-gray-400 mr-2"></i>
                ${search}
            </div>
        `).join('');

        // Event listeners pour les suggestions
        suggestions.querySelectorAll('.suggestion-item').forEach(item => {
            item.addEventListener('click', () => {
                const suggestion = item.dataset.suggestion;
                const searchInput = document.getElementById('search-input');
                if (searchInput) {
                    searchInput.value = suggestion;
                    State.appState.searchQuery = suggestion;
                    this.notifyFilterChange();
                }
                this.hideSearchSuggestions();
            });
        });

        suggestions.classList.remove('hidden');
    },

    hideSearchSuggestions() {
        const suggestions = document.getElementById('search-suggestions');
        if (suggestions) {
            suggestions.classList.add('hidden');
        }
    },

    // Récupérer les recherches récentes
    getRecentSearches() {
        try {
            return JSON.parse(localStorage.getItem('recentSearches') || '[]').slice(0, 5);
        } catch {
            return [];
        }
    },

    // Sauvegarder une recherche
    saveRecentSearch(query) {
        if (!query || query.length < 2) return;

        try {
            let recent = this.getRecentSearches();
            recent = recent.filter(item => item !== query);
            recent.unshift(query);
            recent = recent.slice(0, 10);
            localStorage.setItem('recentSearches', JSON.stringify(recent));
        } catch (error) {
            console.warn('Impossible de sauvegarder la recherche:', error);
        }
    },

    // Ouvrir les filtres avancés
    openAdvancedFilters() {
        const modal = document.getElementById('advanced-filters-modal');
        if (modal) {
            // Pré-remplir avec les valeurs actuelles
            this.populateAdvancedFilters();
            modal.classList.remove('hidden');
        }
    },

    // Fermer les filtres avancés
    closeAdvancedFilters() {
        const modal = document.getElementById('advanced-filters-modal');
        if (modal) {
            modal.classList.add('hidden');
        }
    },

    // Pré-remplir les filtres avancés
    populateAdvancedFilters() {
        const fields = {
            'advanced-date-from': State.appState.dateFrom,
            'advanced-date-to': State.appState.dateTo,
            'weight-min': State.statusSystem.currentFilters.weightMin,
            'weight-max': State.statusSystem.currentFilters.weightMax,
            'from-location-filter': State.statusSystem.currentFilters.fromLocation,
            'to-location-filter': State.statusSystem.currentFilters.toLocation,
            'carrier-filter': State.statusSystem.currentFilters.carrier,
            'validation-filter': State.statusSystem.currentFilters.validation
        };

        Object.entries(fields).forEach(([id, value]) => {
            const element = document.getElementById(id);
            if (element && value) {
                element.value = value;
            }
        });
    },

    // Réinitialiser les filtres avancés
    resetAdvancedFilters() {
        const fields = [
            'advanced-date-from', 'advanced-date-to', 'weight-min', 'weight-max',
            'from-location-filter', 'to-location-filter', 'carrier-filter', 'validation-filter'
        ];

        fields.forEach(id => {
            const element = document.getElementById(id);
            if (element) {
                element.value = '';
            }
        });
    },

    // Appliquer les filtres avancés
    applyAdvancedFilters() {
        const filters = {
            dateFrom: document.getElementById('advanced-date-from')?.value || '',
            dateTo: document.getElementById('advanced-date-to')?.value || '',
            weightMin: document.getElementById('weight-min')?.value || '',
            weightMax: document.getElementById('weight-max')?.value || '',
            fromLocation: document.getElementById('from-location-filter')?.value || '',
            toLocation: document.getElementById('to-location-filter')?.value || '',
            carrier: document.getElementById('carrier-filter')?.value || '',
            validation: document.getElementById('validation-filter')?.value || ''
        };

        // Mettre à jour l'état
        State.appState.dateFrom = filters.dateFrom;
        State.appState.dateTo = filters.dateTo;
        State.StateManager.updateFilters(filters);

        this.closeAdvancedFilters();
        this.notifyFilterChange();
        Utils.toast('Filtres avancés appliqués', 'success');
    },

    // Effacer tous les filtres

    // ✅ CORRECTION: Effacer tous les filtres avec vérification
    clearAllFilters() {
        console.log('Effacement de tous les filtres');

        // Réinitialiser les champs de l'interface
        const searchInput = document.getElementById('search-input');
        const statusFilter = document.getElementById('status-filter');
        const dateFrom = document.getElementById('date-from');
        const dateTo = document.getElementById('date-to');

        if (searchInput) {
            searchInput.value = '';
            console.log('Search input effacé');
        }
        if (statusFilter) {
            statusFilter.value = '';
            console.log('Status filter effacé');
        }
        if (dateFrom) {
            dateFrom.value = '';
            console.log('Date from effacée');
        }
        if (dateTo) {
            dateTo.value = '';
            console.log('Date to effacée');
        }

        // Réinitialiser l'état
        State.appState.searchQuery = '';
        State.appState.statusFilter = '';
        State.appState.dateFrom = '';
        State.appState.dateTo = '';
        State.StateManager.clearFilters();

        this.notifyFilterChange();
        Utils.toast('Filtres effacés', 'info');
    },
    // Actualiser les données
    refreshData() {
        this.loadAvailableStatuses();
        this.notifyFilterChange();
        Utils.toast('Données actualisées', 'success');
    },

    // Notifier les changements de filtres
    // ✅ CORRECTION: Fonction pour notifier les changements améliorée
    notifyFilterChange() {
        console.log('Notification changement filtres:', {
            searchQuery: State.appState.searchQuery,
            statusFilter: State.appState.statusFilter,
            dateFrom: State.appState.dateFrom,
            dateTo: State.appState.dateTo
        });

        // Sauvegarder la recherche si applicable
        if (State.appState.searchQuery) {
            this.saveRecentSearch(State.appState.searchQuery);
        }

        // ✅ Émettre un événement de changement de filtres avec délai
        setTimeout(() => {
            window.dispatchEvent(new CustomEvent('filtersApplied', {
                detail: {
                    searchQuery: State.appState.searchQuery,
                    statusFilter: State.appState.statusFilter,
                    dateFrom: State.appState.dateFrom,
                    dateTo: State.appState.dateTo,
                    advancedFilters: State.statusSystem.currentFilters
                }
            }));
        }, 100);
    },
    // ✅ CORRECTION: Obtenir les paramètres de filtre actuels
    getCurrentFilters() {
        const filters = {
            query: State.appState.searchQuery || '',
            status: State.appState.statusFilter || '',
            dateFrom: State.appState.dateFrom || '',
            dateTo: State.appState.dateTo || '',
            page: State.appState.currentPage || 0,
            size: State.appState.pageSize || 20,
            sort: `${State.appState.sortField || 'createdAt'},${State.appState.sortDirection || 'desc'}`
        };

        console.log('Filtres actuels:', filters);
        return filters;
    },

    // Appliquer des filtres depuis l'extérieur
    applyExternalFilters(filters) {
        if (filters.searchQuery !== undefined) {
            State.appState.searchQuery = filters.searchQuery;
            const searchInput = document.getElementById('search-input');
            if (searchInput) searchInput.value = filters.searchQuery;
        }

        if (filters.statusFilter !== undefined) {
            State.appState.statusFilter = filters.statusFilter;
            const statusFilter = document.getElementById('status-filter');
            if (statusFilter) statusFilter.value = filters.statusFilter;
        }

        if (filters.dateFrom !== undefined) {
            State.appState.dateFrom = filters.dateFrom;
            const dateFrom = document.getElementById('date-from');
            if (dateFrom) dateFrom.value = filters.dateFrom;
        }

        if (filters.dateTo !== undefined) {
            State.appState.dateTo = filters.dateTo;
            const dateTo = document.getElementById('date-to');
            if (dateTo) dateTo.value = filters.dateTo;
        }

        State.StateManager.resetPagination();
        this.notifyFilterChange();
    }
};

// Export du module
window.Filters = Filters;