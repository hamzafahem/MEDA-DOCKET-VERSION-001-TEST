/* ===== MODULE LOOKUP ===== */

const Lookup = {
    // Initialisation du module lookup
    init() {
        this.setupEventListeners();
    },

    // Configuration des événements
    setupEventListeners() {
        const lookupButton = document.getElementById('btn-lookup-status');
        const lookupInput = document.getElementById('lookup-docket-input');
        const closeButton = document.getElementById('btn-close-lookup');

        if (lookupButton) {
            lookupButton.addEventListener('click', () => {
                this.performLookup();
            });
        }

        if (lookupInput) {
            lookupInput.addEventListener('keypress', (e) => {
                if (e.key === 'Enter') {
                    this.performLookup();
                }
            });

            // Validation en temps réel
            lookupInput.addEventListener('input', (e) => {
                this.validateInput(e.target);
            });
        }

        if (closeButton) {
            closeButton.addEventListener('click', () => {
                this.hideLookupResults();
            });
        }

        // Écouter les changements de section
        window.addEventListener('sectionChanged', (event) => {
            if (event.detail.section === 'lookup') {
                this.focusInput();
                this.hideLookupResults();
            }
        });
    },
    // lookup.js
    focusInput() {
        const input = document.getElementById('lookup-docket-input');
        if (input) {
            input.focus();
            input.select();
        }
    },


    // Valider l'entrée utilisateur
    validateInput(input) {
        if (!input) return false;

        const value = input.value.trim();

        if (!value) {
            input.classList.remove('border-red-500');
            input.classList.add('border-gray-200');
            return false;
        }

        // ✅ Validation plus flexible - accepter différents formats
        const patterns = [
            /^[0-9]{3}-[0-9]{6,8}$/,  // Format standard: 235-123456
            /^DCK[0-9]{6}$/,          // Format DCK: DCK000100
            /^[A-Z]{2,3}[0-9]{6,8}$/  // Format général: ABC123456
        ];

        const isValid = patterns.some(pattern => pattern.test(value));

        if (!isValid && value.length < 3) {
            input.classList.add('border-red-500');
            input.classList.remove('border-gray-200');
            return false;
        } else {
            input.classList.remove('border-red-500');
            input.classList.add('border-gray-200');
            return true;
        }
    },
    // Effectuer la recherche
    // Effectuer la recherche
    async performLookup() {
        const input = document.getElementById('lookup-docket-input');
        const docketNumber = input ? input.value.trim() : '';

        console.log('Recherche lookup pour:', docketNumber);

        if (!docketNumber) {
            Utils.toast('Veuillez entrer un numéro de dossier', 'error');
            this.focusInput();
            return;
        }

        // ✅ CORRECTION: Validation plus flexible
        if (!this.validateInput(input)) {
            // Essayer quand même la recherche même si le format n'est pas parfait
            console.warn('Format non standard mais tentative de recherche:', docketNumber);
        }

        try {
            Utils.showLoading();
            console.log('Appel API lookup pour:', docketNumber);

            // ✅ CORRECTION: Gestion d'erreur améliorée
            const data = await API.lookupDocketStatus(docketNumber);
            console.log('Résultat lookup reçu:', data);

            if (!data) {
                throw new Error('Dossier introuvable dans la base de données');
            }

            // ✅ Vérifier si les données sont valides
            if (!data.docketNumber && !data.docketId) {
                throw new Error('Données de réponse invalides');
            }

            this.displayLookupResults(data);
            Utils.toast(`Statuts trouvés pour ${docketNumber}`, 'success');

        } catch (error) {
            console.error('Erreur lookup détaillée:', error);

            // ✅ Messages d'erreur plus spécifiques
            let message = 'Erreur lors de la recherche';

            if (error.message.includes('404') || error.message.includes('introuvable')) {
                message = `Dossier "${docketNumber}" introuvable`;
            } else if (error.message.includes('400')) {
                message = 'Format de numéro invalide';
            } else if (error.message.includes('500')) {
                message = 'Erreur serveur - Service temporairement indisponible';
            } else if (error.message.includes('network') || error.message.includes('fetch')) {
                message = 'Erreur de connexion au serveur';
            } else if (error.message) {
                message = error.message;
            }

            Utils.toast(message, 'error');
            this.hideLookupResults();

            // ✅ AJOUT: Essayer avec des données de démonstration en cas d'erreur API
            if (error.message.includes('serveur') || error.message.includes('connexion')) {
                console.log('Tentative avec données de démonstration');
                this.showDemoResults(docketNumber);
            }
        } finally {
            Utils.hideLoading();
        }
    },

    // ✅ NOUVELLE FONCTION: Afficher des résultats de démonstration
    showDemoResults(docketNumber) {
        const demoData = {
            docketNumber: docketNumber,
            docketId: Math.floor(Math.random() * 1000) + 1,
            currentStatus: 'Shipped',
            totalStatuses: 2,
            statuses: [
                {
                    statusName: 'Shipped',
                    date: new Date().toISOString(),
                    source: 'MANUAL',
                    validatedBy: 'System'
                },
                {
                    statusName: 'Arrived',
                    date: new Date(Date.now() + 86400000).toISOString(),
                    source: 'AUTO',
                    validatedBy: null
                }
            ]
        };

        this.displayLookupResults(demoData);
        Utils.toast('Résultats de démonstration - API non disponible', 'info');
    },
    // Afficher les résultats de la recherche
    // ✅ CORRECTION: Affichage des résultats avec gestion d'erreur
    displayLookupResults(data) {
        const container = document.getElementById('lookup-results');
        if (!container) {
            console.error('Container lookup-results introuvable');
            return;
        }

        try {
            // ✅ Validation des données reçues
            const safeData = {
                docketNumber: data.docketNumber || 'N/A',
                docketId: data.docketId || 'N/A',
                currentStatus: data.currentStatus || 'Inconnu',
                totalStatuses: data.totalStatuses || 0,
                statuses: Array.isArray(data.statuses) ? data.statuses : []
            };

            // Créer le contenu des résultats
            container.innerHTML = `
            <div class="glass rounded-2xl p-6 mb-6">
                <div class="flex items-center justify-between mb-4">
                    <h3 class="text-xl font-bold text-gray-900" id="lookup-docket-title">
                        <i class="fas fa-info-circle text-blue-500 mr-2"></i>
                        Dossier ${safeData.docketNumber}
                    </h3>
                    <button id="btn-close-lookup" class="text-gray-400 hover:text-gray-600">
                        <i class="fas fa-times text-xl"></i>
                    </button>
                </div>

                <div id="lookup-docket-info" class="grid grid-cols-1 md:grid-cols-4 gap-4 mb-6">
                    ${this.renderDocketInfo(safeData)}
                </div>

                <div class="bg-gray-50 rounded-xl p-4">
                    <h4 class="font-semibold text-gray-900 mb-3 flex items-center gap-2">
                        <i class="fas fa-history text-orange-500"></i>
                        Historique des Statuts
                    </h4>
                    <div id="lookup-status-history" class="space-y-2">
                        ${this.renderStatusHistory(safeData.statuses)}
                    </div>
                </div>
            </div>
        `;

            // Re-attacher l'événement de fermeture
            const closeBtn = container.querySelector('#btn-close-lookup');
            if (closeBtn) {
                closeBtn.addEventListener('click', () => {
                    this.hideLookupResults();
                });
            }

            // Attacher les événements aux boutons de copie
            this.attachCopyEvents(container);

            container.classList.remove('hidden');
            console.log('Résultats affichés avec succès');

        } catch (error) {
            console.error('Erreur affichage résultats:', error);
            container.innerHTML = `
            <div class="glass rounded-2xl p-6 text-center">
                <i class="fas fa-exclamation-triangle text-red-500 text-3xl mb-3"></i>
                <h3 class="text-lg font-bold text-gray-900 mb-2">Erreur d'affichage</h3>
                <p class="text-gray-600">Impossible d'afficher les résultats</p>
                <button onclick="Lookup.hideLookupResults()" class="mt-3 px-4 py-2 bg-red-600 text-white rounded-lg">
                    Fermer
                </button>
            </div>
        `;
            container.classList.remove('hidden');
        }
    },

    // Rendre les informations du dossier
    renderDocketInfo(data) {
        return `
            <div class="bg-white border border-gray-200 rounded-xl p-4 hover:shadow-md transition-shadow">
                <div class="text-xs text-gray-500">Numéro Dossier</div>
                <div class="font-bold text-xl text-blue-900 flex items-center gap-2">
                    ${data.docketNumber}
                    <button class="copy-btn text-sm text-gray-400 hover:text-blue-600" data-copy="${data.docketNumber}">
                        <i class="fas fa-copy"></i>
                    </button>
                </div>
            </div>
            <div class="bg-white border border-gray-200 rounded-xl p-4 hover:shadow-md transition-shadow">
                <div class="text-xs text-gray-500">ID Dossier</div>
                <div class="font-semibold text-gray-900">#${data.docketId}</div>
            </div>
            <div class="bg-white border border-gray-200 rounded-xl p-4 hover:shadow-md transition-shadow">
                <div class="text-xs text-gray-500">Statut Actuel</div>
                <span class="status-badge ${Utils.statusClass(data.currentStatus)}">${data.currentStatus}</span>
            </div>
            <div class="bg-white border border-gray-200 rounded-xl p-4 hover:shadow-md transition-shadow">
                <div class="text-xs text-gray-500">Total Statuts</div>
                <div class="font-semibold text-purple-900">${data.totalStatuses}</div>
            </div>
        `;
    },

    // Rendre l'historique des statuts
    renderStatusHistory(statuses) {
        if (!statuses.length) {
            return `
                <div class="text-center text-gray-500 py-8">
                    <i class="fas fa-history text-4xl mb-3 text-gray-300"></i>
                    <div>Aucun historique de statut disponible</div>
                </div>
            `;
        }

        return statuses.map((status, index) => `
            <div class="status-history-item flex items-center justify-between p-3 bg-white rounded-lg border border-gray-200 hover:shadow-md transition-all">
                <div class="flex items-center gap-3">
                    <div class="timeline-dot ${index === statuses.length - 1 ? 'current' : 'completed'}">
                        ${index + 1}
                    </div>
                    <div>
                        <div class="font-semibold text-gray-900">${status.statusName}</div>
                        <div class="text-sm text-gray-600">${Utils.formatDate(status.date)}</div>
                    </div>
                </div>
                <div class="flex items-center gap-2">
                    <span class="status-source-badge ${status.source === 'MANUAL' ? 'source-manual' : 'source-auto'}">
                        ${status.source}
                    </span>
                    ${status.validatedBy ? `<span class="text-xs text-gray-500">par ${status.validatedBy}</span>` : ''}
                    ${status.statusName ? `<button class="copy-btn text-xs text-gray-400 hover:text-blue-600 ml-2" data-copy="${status.statusName}"><i class="fas fa-copy"></i></button>` : ''}
                </div>
            </div>
        `).join('');
    },

    // Attacher les événements de copie
    attachCopyEvents(container) {
        container.querySelectorAll('.copy-btn').forEach(button => {
            button.addEventListener('click', (e) => {
                e.stopPropagation();
                const textToCopy = button.dataset.copy;
                Utils.copyToClipboard(textToCopy);
            });
        });
    },

    // Masquer les résultats
    hideLookupResults() {
        const container = document.getElementById('lookup-results');
        if (container) {
            container.classList.add('hidden');
        }
    },

    // Recherche depuis un lien externe (utilisé par d'autres modules)
    performExternalLookup(docketNumber) {
        // Changer vers la section lookup
        State.StateManager.switchSection('lookup');

        // Remplir le champ et effectuer la recherche
        setTimeout(() => {
            const input = document.getElementById('lookup-docket-input');
            if (input) {
                input.value = docketNumber;
                this.performLookup();
            }
        }, 100);
    },

    // Nettoyer le module
    cleanup() {
        this.hideLookupResults();
        const input = document.getElementById('lookup-docket-input');
        if (input) {
            input.value = '';
            input.classList.remove('border-red-500');
            input.classList.add('border-gray-200');
        }
    }
};

// Export du module
window.Lookup = Lookup;