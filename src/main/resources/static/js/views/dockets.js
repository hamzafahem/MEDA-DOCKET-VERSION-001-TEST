/* ===== MODULE DOSSIERS ===== */

const Dockets = {
    // Initialisation du module
    init() {
        this.createAddForm();
        this.setupEventListeners();
        this.setupPagination();
        this.setupSorting();
    },

    // Créer le formulaire d'ajout/modification
    createAddForm() {
        const form = document.getElementById('add-docket-form');
        if (!form) return;

        form.innerHTML = `
            <h4 id="add-docket-title" class="text-2xl font-semibold text-center text-orange-600 mb-2">
                Ajouter un Docket
            </h4>

            <div class="flex gap-x-4">
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">N° Docket</p>
                    <input name="docketNumber" required minlength="10" maxlength="12"
                        class="w-full h-11 border rounded-md px-3"
                        placeholder="235-123456 ou 157-86538793" />
                </div>
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Expéditeur</p>
                    <input name="sender" required class="w-full h-11 border rounded-md px-3"
                        placeholder="Expéditeur" />
                </div>
            </div>

            <div class="flex gap-x-4">
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Destinataire</p>
                    <input name="receiver" required class="w-full h-11 border rounded-md px-3"
                        placeholder="Destinataire" />
                </div>
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">De</p>
                    <input name="fromLocation" class="w-full h-11 border rounded-md px-3"
                        placeholder="Casablanca" />
                </div>
            </div>

            <div class="flex gap-x-4">
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Vers</p>
                    <input name="toLocation" class="w-full h-11 border rounded-md px-3"
                        placeholder="Paris" />
                </div>
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Vol</p>
                    <input name="flight" class="w-full h-11 border rounded-md px-3" placeholder="AT123" />
                </div>
            </div>

            <div class="flex gap-x-4">
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Transporteur</p>
                    <input name="carrier" class="w-full h-11 border rounded-md px-3"
                        placeholder="Royal Air Maroc" />
                </div>
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Nombre de colis</p>
                    <input type="number" min="1" name="packageCount"
                        class="w-full h-11 border rounded-md px-3" placeholder="1" />
                </div>
            </div>

            <div class="flex gap-x-4">
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Poids (kg)</p>
                    <input type="number" step="0.01" min="0" name="weight"
                        class="w-full h-11 border rounded-md px-3" placeholder="5.50" />
                </div>
                <div class="flex-1">
                    <p class="text-sm font-medium mb-1">Statut</p>
                    <select name="status" class="w-full h-11 border rounded-md px-3">
                        <option value="Shipped" selected>Shipped (Par défaut)</option>
                        <option value="Arrived">Arrived</option>
                        <option value="Transfer">Transfer</option>
                        <option value="Cleared">Cleared</option>
                        <option value="Delivered">Delivered</option>
                        <option value="Pending">Pending</option>
                        <option value="Cancelled">Cancelled</option>
                    </select>
                </div>
            </div>

            <div class="pt-4 flex justify-between gap-4">
                <button id="btn-cancel-add" type="button"
                    class="py-3 px-6 rounded-lg bg-gray-500 text-white w-full">Annuler</button>
                <button id="btn-save-add" type="submit"
                    class="py-3 px-6 rounded-lg bg-orange-600 hover:bg-orange-700 text-white w-full">Enregistrer</button>
            </div>
        `;
    },

    // Configuration des événements
    setupEventListeners() {
        // Bouton nouveau dossier
        const addButton = document.getElementById('btn-add-docket');
        if (addButton) {
            addButton.addEventListener('click', () => {
                State.StateManager.switchSection('dockets');
                setTimeout(() => this.openDocketModal('add'), 50);
            });
        }

        // Boutons de fermeture du modal
        const closeButton = document.getElementById('btn-close-add');
        const cancelButton = document.getElementById('btn-cancel-add');

        [closeButton, cancelButton].forEach(button => {
            if (button) {
                button.addEventListener('click', () => {
                    this.closeAddModal();
                });
            }
        });

        // Soumission du formulaire
        const form = document.getElementById('add-docket-form');
        if (form) {
            form.addEventListener('submit', (e) => {
                e.preventDefault();
                this.handleFormSubmit(e);
            });
        }

        // Upload CSV
        const uploadButton = document.getElementById('btn-upload-csv');
        const csvInput = document.getElementById('csv-file-input');

        if (uploadButton) {
            uploadButton.addEventListener('click', () => {
                csvInput.click();
            });
        }

        if (csvInput) {
            csvInput.addEventListener('change', (e) => {
                this.handleCsvUpload(e);
            });
        }

        // Export
        const exportButton = document.getElementById('btn-export');
        if (exportButton) {
            exportButton.addEventListener('click', () => {
                this.handleExport();
            });
        }

        // Écouter les changements de filtres
        window.addEventListener('filtersApplied', () => {
            this.loadDockets();
        });

        // Écouter les changements de section
        window.addEventListener('sectionChanged', (event) => {
            if (event.detail.section === 'dockets') {
                this.loadDockets();
            }
        });
    },

    // Configuration de la pagination
    setupPagination() {
        const prevButton = document.getElementById('btn-prev');
        const nextButton = document.getElementById('btn-next');
        const pageSizeSelect = document.getElementById('page-size');

        if (prevButton) {
            prevButton.addEventListener('click', () => {
                if (State.appState.currentPage > 0) {
                    State.appState.currentPage--;
                    this.loadDockets();
                }
            });
        }

        if (nextButton) {
            nextButton.addEventListener('click', () => {
                if (State.appState.currentPage < State.appState.totalPages - 1) {
                    State.appState.currentPage++;
                    this.loadDockets();
                }
            });
        }

        if (pageSizeSelect) {
            pageSizeSelect.addEventListener('change', (e) => {
                State.appState.pageSize = parseInt(e.target.value);
                State.StateManager.resetPagination();
                this.loadDockets();
            });
        }
    },

    // Configuration du tri
    setupSorting() {
        document.querySelectorAll('.sortable').forEach(header => {
            header.addEventListener('click', () => {
                const sortField = header.dataset.sort;

                if (State.appState.sortField === sortField) {
                    State.appState.sortDirection = State.appState.sortDirection === 'asc' ? 'desc' : 'asc';
                } else {
                    State.appState.sortField = sortField;
                    State.appState.sortDirection = 'asc';
                }

                this.updateSortIndicators();
                this.loadDockets();
            });
        });
    },

    // Mettre à jour les indicateurs de tri
    updateSortIndicators() {
        document.querySelectorAll('.sortable i').forEach(icon => {
            icon.className = 'fas fa-sort ml-1';
        });

        const activeHeader = document.querySelector(`[data-sort="${State.appState.sortField}"] i`);
        if (activeHeader) {
            activeHeader.className = `fas fa-sort-${State.appState.sortDirection === 'asc' ? 'up' : 'down'} ml-1`;
        }
    },

    // Charger la liste des dossiers
    async loadDockets() {
        try {
            Utils.showLoading();

            const params = Filters.getCurrentFilters();
            const pageResult = await API.fetchDockets(params);

            if (pageResult) {
                const content = pageResult.content || pageResult.items || [];
                const totalElements = pageResult.totalElements || content.length;
                const pageSize = pageResult.size || State.appState.pageSize;
                const totalPages = pageResult.totalPages || Math.max(1, Math.ceil(totalElements / pageSize));

                State.StateManager.setState({
                    dockets: content,
                    totalElements,
                    totalPages
                });

                // Collecter les statuts pour les filtres
                content.forEach(docket => {
                    if (docket.status) {
                        State.appState.availableStatuses.add(docket.status);
                    }
                });

                this.renderDocketsTable();
                this.renderPagination();
            } else {
                throw new Error('Aucune donnée reçue');
            }

        } catch (error) {
            console.error('Erreur chargement dockets:', error);
            Utils.toast('Erreur chargement des dossiers', 'error');
            this.renderDemoData();
        } finally {
            Utils.hideLoading();
        }
    },

    // Rendre les données de démonstration
    renderDemoData() {
        const demoData = [
            {
                id: 1,
                docketNumber: 'DCK000100',
                sender: 'MedAfrica Pharma',
                receiver: 'Clinique Hassan II',
                status: 'Shipped',
                createdAt: new Date().toISOString()
            },
            {
                id: 2,
                docketNumber: 'DCK000101',
                sender: 'Global Medical',
                receiver: 'Hopital Ibn Sina',
                status: 'Arrived',
                createdAt: new Date(Date.now() - 86400000).toISOString()
            },
            {
                id: 3,
                docketNumber: 'DCK000102',
                sender: 'Pharma Express',
                receiver: 'Centre Hospitalier',
                status: 'Transfer',
                createdAt: new Date(Date.now() - 172800000).toISOString()
            }
        ];

        State.StateManager.setState({
            dockets: demoData,
            totalElements: demoData.length,
            totalPages: 1
        });

        this.renderDocketsTable();
        this.renderPagination();
    },

    // Rendre le tableau des dossiers
    renderDocketsTable() {
        const tbody = document.getElementById('dockets-tbody');
        if (!tbody) return;

        tbody.innerHTML = '';

        if (!State.appState.dockets.length) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" class="px-6 py-12 text-center text-gray-500">
                        <i class="fas fa-inbox text-3xl mb-3 text-gray-300"></i>
                        <div>Aucun dossier trouvé</div>
                    </td>
                </tr>
            `;
            return;
        }

        State.appState.dockets.forEach(docket => {
            const row = document.createElement('tr');
            row.className = 'hover:bg-gray-50 transition-colors';

            row.innerHTML = `
                <td class="px-6 py-4 text-gray-600">${docket.id}</td>
                <td class="px-6 py-4 font-medium text-gray-900">
                    <button class="text-blue-600 hover:text-blue-800 hover:underline btn-lookup-inline" data-docket="${docket.docketNumber}">
                        ${docket.docketNumber || '-'}
                    </button>
                </td>
                <td class="px-6 py-4 text-gray-600">${Utils.formatDate(docket.createdAt)}</td>
                <td class="px-6 py-4 text-gray-800">${Utils.sanitizeString(docket.sender) || '-'}</td>
                <td class="px-6 py-4 text-gray-800">${Utils.sanitizeString(docket.receiver) || '-'}</td>
                <td class="px-6 py-4">
                    <span class="status-badge ${Utils.statusClass(docket.status)}">${docket.status || 'Shipped'}</span>
                </td>
                <td class="px-6 py-4">
                    <div class="flex items-center justify-center gap-2">
                        <button class="btn-show px-2 py-1 rounded-lg bg-green-100 text-green-700 hover:bg-green-200 text-xs font-medium" 
                                data-id="${docket.id}" title="Voir les détails">
                            <i class="fas fa-eye"></i> SHOW
                        </button>
                        <button class="btn-edit px-2 py-1 rounded-lg bg-blue-100 text-blue-700 hover:bg-blue-200 text-xs font-medium" 
                                data-id="${docket.id}" title="Modifier">
                            <i class="fas fa-edit"></i> UPDATE
                        </button>
                        <button class="btn-delete px-2 py-1 rounded-lg bg-red-100 text-red-700 hover:bg-red-200 text-xs font-medium" 
                                data-id="${docket.id}" title="Supprimer">
                            <i class="fas fa-trash"></i> DELETE
                        </button>
                    </div>
                </td>
            `;

            // Double-clic pour ouvrir les détails
            row.addEventListener('dblclick', () => {
                this.showDocketDetails(docket.id);
            });

            tbody.appendChild(row);
        });

        this.attachTableEvents();
    },

    // Attacher les événements du tableau
    attachTableEvents() {
        // Boutons d'action
        document.querySelectorAll('.btn-show').forEach(button => {
            button.addEventListener('click', (e) => {
                this.showDocketDetails(e.currentTarget.dataset.id);
            });
        });

        document.querySelectorAll('.btn-edit').forEach(button => {
            button.addEventListener('click', (e) => {
                this.openDocketModal('edit', e.currentTarget.dataset.id);
            });
        });

        document.querySelectorAll('.btn-delete').forEach(button => {
            button.addEventListener('click', (e) => {
                this.deleteDocket(e.currentTarget.dataset.id);
            });
        });

        // Boutons de lookup inline
        document.querySelectorAll('.btn-lookup-inline').forEach(button => {
            button.addEventListener('click', (e) => {
                e.preventDefault();
                const docketNumber = e.currentTarget.dataset.docket;
                if (docketNumber && window.Lookup) {
                    Lookup.performExternalLookup(docketNumber);
                }
            });
        });
    },

    // Rendre la pagination
    renderPagination() {
        const paginationInfo = document.getElementById('pagination-info');
        const prevButton = document.getElementById('btn-prev');
        const nextButton = document.getElementById('btn-next');

        if (paginationInfo) {
            paginationInfo.textContent = State.appState.totalElements
                ? `${State.appState.currentPage * State.appState.pageSize + 1}-${Math.min((State.appState.currentPage + 1) * State.appState.pageSize, State.appState.totalElements)} sur ${State.appState.totalElements}`
                : '0-0 sur 0';
        }

        if (prevButton) {
            prevButton.disabled = State.appState.currentPage === 0;
        }

        if (nextButton) {
            nextButton.disabled = State.appState.currentPage >= State.appState.totalPages - 1;
        }
    },

    // Ouvrir le modal d'ajout/modification
    openDocketModal(mode = 'add', id = null) {
        const overlay = document.getElementById('add-overlay');
        const form = document.getElementById('add-docket-form');
        const title = document.getElementById('add-docket-title');

        if (!overlay || !form) {
            console.error('Éléments de modal non trouvés');
            return;
        }

        State.appState.editingId = (mode === 'edit') ? id : null;
        title.textContent = (mode === 'edit') ? 'Modifier un Docket' : 'Ajouter un Docket';
        form.reset();

        // Définir "Shipped" comme statut par défaut
        const statusSelect = form.elements['status'];
        if (statusSelect) {
            statusSelect.value = 'Shipped';
        }

        if (mode === 'edit' && id) {
            this.loadDocketForEdit(id);
        }

        overlay.classList.remove('hidden');
    },

    // Charger un dossier pour modification
    async loadDocketForEdit(id) {
        try {
            Utils.showLoading();
            const docket = await API.fetchDocketById(id);
            const form = document.getElementById('add-docket-form');

            if (form && docket) {
                form.elements['docketNumber'].value = docket.docketNumber || '';
                form.elements['sender'].value = docket.sender || '';
                form.elements['receiver'].value = docket.receiver || '';
                form.elements['fromLocation'].value = docket.fromLocation || '';
                form.elements['toLocation'].value = docket.toLocation || '';
                form.elements['flight'].value = docket.flight || '';
                form.elements['carrier'].value = docket.carrier || '';
                form.elements['packageCount'].value = (docket.packageCount ?? '') === 0 ? '' : docket.packageCount;
                form.elements['weight'].value = (docket.weight ?? '') === 0 ? '' : docket.weight;
                form.elements['status'].value = docket.status || 'Shipped';
            }
        } catch (error) {
            Utils.toast('Erreur chargement du dossier', 'error');
            this.closeAddModal();
        } finally {
            Utils.hideLoading();
        }
    },

    // Fermer le modal d'ajout
    closeAddModal() {
        const overlay = document.getElementById('add-overlay');
        if (overlay) {
            overlay.classList.add('hidden');
        }
        State.appState.editingId = null;
    },

    // Gérer la soumission du formulaire

    // Gérer la soumission du formulaire
    async handleFormSubmit(event) {
        event.preventDefault();

        const formData = new FormData(event.target);
        const data = this.extractFormData(formData);

        // ✅ CORRECTION: Validation améliorée
        if (!this.validateFormData(data)) {
            return;
        }

        try {
            Utils.showLoading();

            if (State.appState.editingId) {
                await this.updateDocket(State.appState.editingId, data);
            } else {
                await this.createDocket(data);
            }
        } catch (error) {
            console.error('Erreur soumission formulaire:', error);
            Utils.handleError(error, 'soumission formulaire');
        } finally {
            Utils.hideLoading();
        }
    },

    // ✅ CORRECTION: Extraction des données améliorée
    extractFormData(formData) {
        const data = {
            docketNumber: formData.get('docketNumber')?.trim() || '',
            sender: formData.get('sender')?.trim() || '',
            receiver: formData.get('receiver')?.trim() || '',
            fromLocation: formData.get('fromLocation')?.trim() || '',
            toLocation: formData.get('toLocation')?.trim() || '',
            flight: formData.get('flight')?.trim() || '',
            carrier: formData.get('carrier')?.trim() || '',
            packageCount: formData.get('packageCount') ? parseInt(formData.get('packageCount')) : null,
            weight: formData.get('weight') ? parseFloat(formData.get('weight')) : null,
            status: formData.get('status') || 'Shipped'
        };

        // ✅ Nettoyer les valeurs nulles/vides
        Object.keys(data).forEach(key => {
            if (data[key] === '' || data[key] === null || data[key] === undefined) {
                if (key === 'packageCount' || key === 'weight') {
                    delete data[key]; // Supprimer complètement les champs numériques vides
                } else if (key !== 'status') {
                    data[key] = null; // Garder null pour les autres champs sauf status
                }
            }
        });

        return data;
    },

    // Valider les données du formulaire
    // ✅ CORRECTION: Validation renforcée
    validateFormData(data) {
        // Vérifications obligatoires
        if (!data.docketNumber || data.docketNumber.length < 3) {
            Utils.toast('Le numéro de dossier est requis (min 3 caractères)', 'error');
            return false;
        }

        if (!Utils.validateDocketNumber(data.docketNumber)) {
            Utils.toast('Format de numéro de dossier invalide (ex: 235-123456)', 'error');
            return false;
        }

        if (!data.sender || data.sender.length < 2) {
            Utils.toast('L\'expéditeur est requis (min 2 caractères)', 'error');
            return false;
        }

        if (!data.receiver || data.receiver.length < 2) {
            Utils.toast('Le destinataire est requis (min 2 caractères)', 'error');
            return false;
        }

        // Vérifications numériques
        if (data.packageCount !== null && (data.packageCount < 1 || data.packageCount > 1000)) {
            Utils.toast('Nombre de colis invalide (1-1000)', 'error');
            return false;
        }

        if (data.weight !== null && (data.weight < 0 || data.weight > 10000)) {
            Utils.toast('Poids invalide (0-10000 kg)', 'error');
            return false;
        }

        return true;
    },

    // Créer un nouveau dossier
    // ✅ CORRECTION: Création avec gestion d'erreur améliorée
    async createDocket(data) {
        try {
            console.log('Création dossier avec données:', data);

            const result = await API.createDocket(data);
            console.log('Résultat création:', result);

            // ✅ Vérification améliorée du résultat
            if (result && (result.id || result.success || result.ok)) {
                Utils.toast('Dossier créé avec succès', 'success');
                this.closeAddModal();
                await this.loadDockets();

                // Actualiser les stats
                if (window.Dashboard && Dashboard.loadStats) {
                    Dashboard.loadStats();
                }
            } else {
                throw new Error('Réponse invalide du serveur: ' + JSON.stringify(result));
            }
        } catch (error) {
            console.error('Erreur création dossier:', error);

            // ✅ Messages d'erreur plus spécifiques
            let message = 'Erreur lors de la création du dossier';

            if (error.message.includes('400')) {
                message = 'Données invalides - Vérifiez les champs obligatoires';
            } else if (error.message.includes('409')) {
                message = 'Ce numéro de dossier existe déjà';
            } else if (error.message.includes('500')) {
                message = 'Erreur serveur - Contactez l\'administrateur';
            } else if (error.message) {
                message = error.message;
            }

            Utils.toast(message, 'error');
            throw error;
        }
    },

    // Mettre à jour un dossier
    async updateDocket(id, data) {
        try {
            Utils.showLoading();
            const result = await API.updateDocket(id, data);

            if (!result || !(result.id || result.ok || result.success)) {
                throw new Error('Modification échouée');
            }

            Utils.toast('Dossier modifié avec succès');
            this.closeAddModal();
            this.loadDockets();
        } catch (error) {
            Utils.handleError(error, 'modification');
        } finally {
            Utils.hideLoading();
        }
    },

    // Supprimer un dossier
    async deleteDocket(id) {
        if (!confirm('Êtes-vous sûr de vouloir supprimer ce dossier ?')) {
            return;
        }

        try {
            Utils.showLoading();
            await API.deleteDocket(id);

            Utils.toast('Dossier supprimé avec succès');
            this.loadDockets();

            // Actualiser les stats
            if (window.Dashboard) {
                Dashboard.loadStats();
            }
        } catch (error) {
            Utils.handleError(error, 'suppression');
        } finally {
            Utils.hideLoading();
        }
    },

    // Afficher les détails d'un dossier
    showDocketDetails(id) {
        if (window.Details) {
            Details.showDocketDetails(id);
        } else {
            Utils.toast('Module de détails non disponible', 'error');
        }
    },

    // Gérer l'upload CSV
    async handleCsvUpload(event) {
        const file = event.target.files[0];
        if (!file) return;

        if (!file.name.toLowerCase().endsWith('.csv')) {
            Utils.toast('Veuillez sélectionner un fichier CSV', 'error');
            event.target.value = '';
            return;
        }

        try {
            Utils.showLoading();
            const result = await API.importCsv(file);

            if (result && result.success) {
                Utils.toast('CSV importé avec succès');
                this.loadDockets();

                // Actualiser les stats
                if (window.Dashboard) {
                    Dashboard.loadStats();
                }
            } else {
                throw new Error(result.message || 'Erreur lors de l\'importation');
            }
        } catch (error) {
            Utils.handleError(error, 'import CSV');
        } finally {
            Utils.hideLoading();
            event.target.value = '';
        }
    },

    // Gérer l'export
    handleExport() {
        try {
            const query = State.appState.searchQuery || '';
            API.exportData(query);
            Utils.toast('Export en cours...', 'info');
        } catch (error) {
            Utils.handleError(error, 'export');
        }
    }
};

// Export du module
window.Dockets = Dockets;