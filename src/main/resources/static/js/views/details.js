/* ===== MODULE DÉTAILS ===== */

const Details = {
    currentDocketId: null,
    // ✅ تمكين/تعطيل "التحقق الحر" (Manual Mode)
    allowFreeValidation: false,

    // ترتيب ثابت للخطوات
    timelineOrder: ['Shipped', 'Arrived', 'Transfer', 'Cleared', 'Delivered'],

    // Initialisation du module
    init() {
        this.setupEventListeners();
    },

    // Configuration des événements globaux (fermeture)
    setupEventListeners() {
        const closeButton = document.getElementById('btn-close-details');
        if (closeButton) {
            closeButton.addEventListener('click', () => {
                this.closeDetailsModal();
            });
        }

        // Fermer avec Escape
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') {
                const modal = document.getElementById('modal-details');
                if (modal && !modal.classList.contains('hidden')) {
                    this.closeDetailsModal();
                }
            }
        });
    },

    // Afficher les détails d'un dossier
    async showDocketDetails(id) {
        try {
            Utils.showLoading();
            this.currentDocketId = id;

            const docket = await API.fetchDocketById(id);
            this.renderDocketInfo(docket);
            await this.renderTimeline(id, docket.docketNumber);
            await this.loadDocuments(id);

            const modal = document.getElementById('modal-details');
            if (modal) modal.classList.remove('hidden');

        } catch (error) {
            Utils.handleError(error, 'chargement des détails');
        } finally {
            Utils.hideLoading();
        }
    },

    // Rendre les informations du dossier + header timeline
    renderDocketInfo(docket) {
        const titleElement = document.getElementById('details-title');
        const contentElement = document.getElementById('details-content');

        if (titleElement) {
            titleElement.textContent = `Dossier ${docket.docketNumber || docket.id}`;
        }

        if (contentElement) {
            contentElement.innerHTML = `
                <div id="details-grid" class="grid grid-cols-1 md:grid-cols-3 gap-4 mb-8">
                    ${this.createInfoCard('N° Dossier', docket.docketNumber || '-', 'text-blue-900')}
                    ${this.createInfoCard('Expéditeur', docket.sender || '-', 'text-green-900')}
                    ${this.createInfoCard('Destinataire', docket.receiver || '-', 'text-purple-900')}
                    ${this.createInfoCard('De', docket.fromLocation || '-', 'text-orange-900')}
                    ${this.createInfoCard('Vers', docket.toLocation || '-', 'text-red-900')}
                    ${this.createInfoCard('Poids', docket.weight ? docket.weight + ' kg' : '-', 'text-gray-900')}
                    ${this.createInfoCard('Statut', docket.status || 'Pending', 'text-gray-900', true)}
                    ${this.createInfoCard('Vol', docket.flight || '-', 'text-indigo-900')}
                    ${this.createInfoCard('Transporteur', docket.carrier || '-', 'text-teal-900')}
                </div>

                <!-- Timeline Section -->
                <div class="timeline-container mb-6">
                    <div class="timeline-header">
                        <div class="flex flex-col gap-4 md:flex-row md:items-center md:justify-between mb-6">
                            <h4 class="text-2xl font-bold text-gray-900 flex items-center gap-3">
                                <i class="fas fa-route text-orange-500"></i> 
                                Statut du dossier
                            </h4>

                            <div class="flex flex-wrap items-center gap-3">
                                <!-- ✅ Toggle Mode manuel (تحقق حر) -->
                                <label class="inline-flex items-center gap-2 text-sm">
                                    <input type="checkbox" id="toggle-manual-mode" class="h-4 w-4">
                                    <span>Mode manuel (valider n'importe quelle étape)</span>
                                </label>

                                <div class="inline-flex items-center gap-3 bg-white rounded-lg px-4 py-2 border">
                                    <span class="text-sm text-gray-600">Statut actuel:</span>
                                    <span class="status-badge ${Utils.statusClass(docket.status)}" id="current-status">${docket.status || 'Pending'}</span>
                                    <button id="btn-refresh-timeline" class="text-blue-600 hover:text-blue-800 text-sm">
                                        <i class="fas fa-sync-alt"></i> Actualiser
                                    </button>
                                </div>
                            </div>
                        </div>
                        
                        <div class="lta-input-container">
                            <label class="block text-sm font-semibold text-gray-700 mb-3">
                                <i class="fas fa-calendar-alt text-blue-500 mr-2"></i>
                                Date et Heure LTA (Landing Time Approval)
                            </label>
                            <div class="flex flex-col sm:flex-row gap-3 items-end">
                                <div class="flex-1">
                                    <input type="datetime-local" id="lta-input" class="datetime-input w-full">
                                </div>
                                <div class="flex gap-2">
                                    <button id="btn-preview-timeline" class="control-button btn-preview">
                                        <i class="fas fa-eye"></i>
                                        Prévisualiser
                                    </button>
                                    <button id="btn-apply-timeline" class="control-button btn-apply">
                                        <i class="fas fa-check"></i>
                                        Appliquer
                                    </button>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div id="timeline-steps" class="space-y-4">
                        <!-- Timeline sera rendue ici -->
                    </div>
                </div>

                <!-- Documents Section -->
                <div class="glass rounded-xl p-6">
                    <h4 class="text-lg font-bold text-gray-900 mb-6">
                        <i class="fas fa-paperclip text-orange-500"></i> Documents attachés
                    </h4>
                    <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
                        <div class="doc-upload-zone rounded-xl p-6">
                            <h5 class="font-semibold text-gray-900 mb-4">
                                <i class="fas fa-file-alt text-blue-500"></i> LTA
                            </h5>
                            <input type="file" id="lta-file" accept=".pdf,.doc,.docx,.xlsx,.jpg,.png" class="hidden" multiple>
                            <button id="btn-upload-lta" class="w-full px-4 py-3 rounded-lg bg-blue-50 border-2 border-blue-200 text-blue-700 hover:bg-blue-100">
                                <i class="fas fa-upload"></i> Téléverser LTA
                            </button>
                            <div id="lta-documents" class="space-y-2 min-h-[96px] mt-3"></div>
                        </div>
                        <div class="doc-upload-zone rounded-xl p-6">
                            <h5 class="font-semibold text-gray-900 mb-4">
                                <i class="fas fa-file-check text-green-500"></i> POD
                            </h5>
                            <input type="file" id="pod-file" accept=".pdf,.doc,.docx,.xlsx,.jpg,.png" class="hidden" multiple>
                            <button id="btn-upload-pod" class="w-full px-4 py-3 rounded-lg bg-green-50 border-2 border-green-200 text-green-700 hover:bg-green-100">
                                <i class="fas fa-upload"></i> Téléverser POD
                            </button>
                            <div id="pod-documents" class="space-y-2 min-h-[96px] mt-3"></div>
                        </div>
                    </div>
                </div>
            `;
        }

        // Attacher les événements de la timeline + LTA default + toggle manual
        this.setupTimelineEvents();
    },

    // Créer une carte d'information
    createInfoCard(label, value, textColor, isStatus = false) {
        const displayValue = isStatus
            ? `<span class="status-badge ${Utils.statusClass(value)}">${Utils.sanitizeString(value)}</span>`
            : `<div class="font-semibold ${textColor}">${Utils.sanitizeString(value)}</div>`;

        return `
            <div class="bg-white border border-gray-200 rounded-xl p-4 hover:shadow-md transition-shadow">
                <div class="text-xs text-gray-500">${label}</div>
                ${displayValue}
            </div>
        `;
    },

    // Configuration des événements de timeline
    setupTimelineEvents() {
        const previewButton = document.getElementById('btn-preview-timeline');
        const applyButton = document.getElementById('btn-apply-timeline');
        const refreshButton = document.getElementById('btn-refresh-timeline');
        const manualToggle = document.getElementById('toggle-manual-mode');

        if (previewButton) previewButton.addEventListener('click', () => this.previewTimeline());
        if (applyButton) applyButton.addEventListener('click', () => this.applyTimeline());
        if (refreshButton) refreshButton.addEventListener('click', () => this.refreshTimeline());

        // ✅ LTA par défaut (format مضبوط) + ensure enabled
        const ltaInput = document.getElementById('lta-input');
        if (ltaInput) {
            const now = new Date();
            const year = now.getFullYear();
            const month = String(now.getMonth() + 1).padStart(2, '0');
            const day = String(now.getDate()).padStart(2, '0');
            const hours = String(now.getHours()).padStart(2, '0');
            const minutes = String(now.getMinutes()).padStart(2, '0');
            ltaInput.value = `${year}-${month}-${day}T${hours}:${minutes}`;
            ltaInput.disabled = false;
            ltaInput.readOnly = false;
        }

        // ✅ Toggle manual mode (تحقّق حر)
        if (manualToggle) {
            manualToggle.checked = this.allowFreeValidation;
            manualToggle.addEventListener('change', async () => {
                this.allowFreeValidation = manualToggle.checked;
                // إعادة بناء التايملاين بنفس الحالة الحالية
                await this.refreshTimeline();
                Utils.toast(this.allowFreeValidation ? 'Mode manuel activé' : 'Mode manuel désactivé', 'info');
            });
        }

        // ✅ ربط أزرار VALIDER المتولّدة
        this.attachValidationEvents();
    },

    // Attacher événements validation (للأزرار اللي تولدات)
    attachValidationEvents() {
        document.querySelectorAll('.btn-validate').forEach(button => {
            if (!button.disabled) {
                button.addEventListener('click', (e) => {
                    const btn = e.target.closest('.btn-validate');
                    const stepName = btn?.dataset?.stepName || e.target?.dataset?.stepName;
                    if (stepName) this.validateTimelineStep(stepName);
                });
            }
        });

        // تهيئة قيم datetime inputs الخدامين
        document.querySelectorAll('.datetime-input').forEach(input => {
            const stepName = input.dataset.stepName;
            const isDisabled = input.disabled;
            if (!isDisabled && stepName && !input.value) {
                const now = new Date();
                input.value = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}T${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
            }
        });
    },

    // ==== Rendre la timeline planifiée (prévisualisation) ====
    renderPlannedTimeline(planned) {
        try {
            const container = document.getElementById('timeline-steps');
            if (!container) return;

            // Support formats: [] | {steps:[]} | {statuses:[]}
            const steps = Array.isArray(planned) ? planned
                : Array.isArray(planned?.steps) ? planned.steps
                    : Array.isArray(planned?.statuses) ? planned.statuses
                        : [];

            if (!steps.length) {
                this.renderEmptyTimeline();
                return;
            }

            // Normaliser
            const norm = (s) => ({
                statusName: s.statusName || s.name || s.status || '',
                date: s.date || s.plannedAt || s.when || null,
                source: s.source || 'PLANNED',
                validatedAt: s.validatedAt || null,
                validatedBy: s.validatedBy || null
            });

            container.innerHTML = '';

            this.timelineOrder.forEach((stepName, index) => {
                const raw = steps.find(s => (s.statusName || s.name || s.status) === stepName);
                const s = raw ? norm(raw) : null;

                // preview: نعتبرها current/pending إلا إذا validatedAt موجود
                const status = s?.validatedAt ? 'completed' : (s ? 'current' : 'pending');

                const stepEl = this.createTimelineStep(stepName, status, index + 1, s);
                container.appendChild(stepEl);
            });

            // تحديث شارة "Statut actuel" حسب أول planned
            const firstPlanned = steps.find(Boolean);
            const currentStatusEl = document.getElementById('current-status');
            if (currentStatusEl && firstPlanned?.statusName) {
                currentStatusEl.textContent = firstPlanned.statusName;
                currentStatusEl.className = `status-badge ${Utils.statusClass(firstPlanned.statusName)}`;
            }

            // ربط أزرار "VALIDER"
            this.attachValidationEvents();

        } catch (err) {
            this.renderErrorTimeline(err.message || 'Erreur lors du rendu de la prévisualisation');
        }
    },

    // رندر التايملاين من حالة السيرفر
    async renderTimeline(docketId, docketNumber) {
        const container = document.getElementById('timeline-steps');
        if (!container) return;

        try {
            if (docketNumber) {
                const statusData = await API.lookupDocketStatus(docketNumber);
                this.renderTimelineFromStatus(statusData);
            } else {
                this.renderEmptyTimeline();
            }
        } catch (error) {
            console.error('Erreur timeline:', error);
            this.renderErrorTimeline(error.message);
        }
    },

    // Rendre depuis statusData: { currentStatus, statuses:[{statusName,validatedAt,...}] }
    renderTimelineFromStatus(statusData) {
        const container = document.getElementById('timeline-steps');
        if (!container) return;

        // Mettre à jour le statut actuel (badge)
        const currentStatusElement = document.getElementById('current-status');
        if (currentStatusElement) {
            const cs = statusData.currentStatus || 'Pending';
            currentStatusElement.textContent = cs;
            currentStatusElement.className = `status-badge ${Utils.statusClass(cs)}`;
        }

        // Vide؟
        if (!statusData.statuses || statusData.statuses.length === 0) {
            this.renderEmptyTimeline();
            return;
        }

        container.innerHTML = '';

        const cs = statusData.currentStatus;
        this.timelineOrder.forEach((stepName, index) => {
            const existingStatus = statusData.statuses.find(s => s.statusName === stepName) || null;
            const isCompleted = !!existingStatus;
            const isCurrent = cs === stepName;
            const status = isCompleted ? 'completed' : isCurrent ? 'current' : 'pending';

            const stepElement = this.createTimelineStep(stepName, status, index + 1, existingStatus);
            container.appendChild(stepElement);
        });

        // ربط أزرار "VALIDER" (احتياطياً)
        this.attachValidationEvents();
    },

    // عنصر خطوة واحد (يحترم manual mode)
    createTimelineStep(stepName, status, stepNumber, statusData = null) {
        const stepDiv = document.createElement('div');
        stepDiv.className = `timeline-step ${status}`;

        const isValidated = !!(statusData && statusData.validatedAt);
        // ✅ manual mode يسمح بالتصديق لأي خطوة
        const canValidate = this.allowFreeValidation || status === 'current' || status === 'completed';

        stepDiv.innerHTML = `
            <div class="flex items-start gap-4">
                <div class="status-dot ${status}">
                    ${isValidated ? '<i class="fas fa-check"></i>' : stepNumber}
                </div>
                <div class="flex-1">
                    <div class="flex items-center justify-between mb-3">
                        <div>
                            <h5 class="font-bold text-lg text-gray-900">${Utils.sanitizeString(stepName)}</h5>
                            <div class="text-sm text-gray-600">
                                ${statusData && statusData.date ? 'Planifié: ' + Utils.formatDate(statusData.date) : 'Non planifié'}
                            </div>
                        </div>
                        <div class="flex items-center gap-2">
                            ${statusData && statusData.source ? `<span class="text-xs px-2 py-1 rounded-full bg-blue-100 text-blue-700">${Utils.sanitizeString(statusData.source)}</span>` : ''}
                            <span class="status-badge badge-${status}">
                                ${status === 'completed' ? 'Validé' : status === 'current' ? 'Actuel' : 'En attente'}
                            </span>
                        </div>
                    </div>

                    ${isValidated ? `
                        <div class="status-info">
                            <i class="fas fa-clock mr-2"></i>
                            Validé le ${Utils.formatDate(statusData.validatedAt)}
                            ${statusData?.validatedBy ? ` par ${Utils.sanitizeString(statusData.validatedBy)}` : ''}
                        </div>
                    ` : `
                        <div class="flex items-center gap-3 mb-2">
                            <input type="datetime-local" class="datetime-input flex-1" ${!canValidate ? 'disabled' : ''} data-step-name="${Utils.sanitizeString(stepName)}">
                            <button class="btn-validate ${!canValidate ? 'opacity-60 cursor-not-allowed' : ''}" ${!canValidate ? 'disabled' : ''} data-step-name="${Utils.sanitizeString(stepName)}">
                                <i class="fas fa-check mr-1"></i>
                                VALIDER
                            </button>
                        </div>
                        ${!canValidate ? '<div class="status-info text-xs text-gray-500">Ce statut sera disponible après validation du précédent</div>' : ''}
                    `}
                </div>
            </div>
        `;

        // Event "VALIDER" محلي
        const validateButton = stepDiv.querySelector('.btn-validate');
        if (validateButton && canValidate) {
            validateButton.addEventListener('click', async () => {
                const inputEl = stepDiv.querySelector('.datetime-input');
                const dateValue = inputEl && inputEl.value ? new Date(inputEl.value) : new Date();
                try {
                    Utils.showLoading();
                    const validatedNoZ = Utils.toLocalIsoNoZ(dateValue);
                    await API.validateStatus(this.currentDocketId, stepName, validatedNoZ);
                    await this.refreshTimeline();
                    Utils.toast(`Statut "${stepName}" validé avec succès`, 'success');
                } catch (error) {
                    Utils.handleError(error, 'validation statut');
                } finally {
                    Utils.hideLoading();
                }
            });
        }

        return stepDiv;
    },

    // Rendre une timeline vide
    renderEmptyTimeline() {
        const container = document.getElementById('timeline-steps');
        if (container) {
            container.innerHTML = `
                <div class="text-center text-gray-500 py-8">
                    <i class="fas fa-clock text-4xl mb-3 text-gray-300"></i>
                    <div>Aucun historique de statut disponible</div>
                    <div class="text-sm mt-2">Utilisez les outils de timeline pour créer un planning automatique</div>
                </div>
            `;
        }
    },

    // Rendre une timeline d'erreur
    renderErrorTimeline(errorMessage) {
        const container = document.getElementById('timeline-steps');
        if (container) {
            container.innerHTML = `
                <div class="text-red-600 text-center py-8">
                    <i class="fas fa-exclamation-triangle text-4xl mb-3"></i>
                    <div>Erreur lors du chargement de la timeline</div>
                    <div class="text-sm mt-2">${Utils.sanitizeString(errorMessage)}</div>
                </div>
            `;
        }
    },

    // Prévisualiser la timeline (Auto mode: LTA واحدة)
    async previewTimeline() {
        if (!this.currentDocketId) return;

        const ltaInput = document.getElementById('lta-input');
        if (!ltaInput || !ltaInput.value) {
            Utils.toast('Veuillez sélectionner une date LTA', 'error');
            return;
        }

        try {
            Utils.showLoading();
            const ltaDate = new Date(ltaInput.value);
            const ltaNoZ = Utils.toLocalIsoNoZ(ltaDate);

            const plannedTimeline = await API.fetchPlannedTimeline(this.currentDocketId, ltaNoZ);
            this.renderPlannedTimeline(plannedTimeline);

            Utils.toast('Timeline prévisualisée avec succès', 'success');
        } catch (error) {
            Utils.handleError(error, 'prévisualisation timeline');
        } finally {
            Utils.hideLoading();
        }
    },

    // Appliquer la timeline (Auto mode)
    async applyTimeline() {
        if (!this.currentDocketId) return;

        const ltaInput = document.getElementById('lta-input');
        if (!ltaInput || !ltaInput.value) {
            Utils.toast('Veuillez sélectionner une date LTA', 'error');
            return;
        }

        try {
            Utils.showLoading();
            const ltaDate = new Date(ltaInput.value);
            const ltaNoZ = Utils.toLocalIsoNoZ(ltaDate);

            await API.applyTimeline(this.currentDocketId, ltaNoZ, true);
            await this.refreshTimeline();

            Utils.toast('Timeline appliquée et sauvegardée', 'success');
        } catch (error) {
            Utils.handleError(error, 'application timeline');
        } finally {
            Utils.hideLoading();
        }
    },

    // Actualiser la timeline depuis serveur
    async refreshTimeline() {
        if (!this.currentDocketId) return;

        try {
            const docket = await API.fetchDocketById(this.currentDocketId);
            await this.renderTimeline(this.currentDocketId, docket.docketNumber);
            Utils.toast('Timeline actualisée', 'success');
        } catch (error) {
            Utils.handleError(error, 'actualisation timeline');
        }
    },

    // Valider خطوة واحدة (Manual per-step)
    async validateTimelineStep(stepName) {
        if (!this.currentDocketId) return;

        const input = document.querySelector(`input[data-step-name="${CSS.escape(stepName)}"]`);
        if (!input) return;

        const dateValue = input.value ? new Date(input.value) : new Date();

        try {
            Utils.showLoading();
            const validatedNoZ = Utils.toLocalIsoNoZ(dateValue);

            await API.validateStatus(this.currentDocketId, stepName, validatedNoZ);
            await this.refreshTimeline();

            Utils.toast(`Statut "${stepName}" validé avec succès`, 'success');
        } catch (error) {
            Utils.handleError(error, 'validation statut');
        } finally {
            Utils.hideLoading();
        }
    },

    // ===== Documents =====
    async loadDocuments(docketId) {
        try {
            const [ltaDocuments, podDocuments] = await Promise.all([
                API.listDocuments(docketId, 'LTA'),
                API.listDocuments(docketId, 'POD')
            ]);

            this.renderDocuments('lta', docketId, ltaDocuments);
            this.renderDocuments('pod', docketId, podDocuments);
            this.setupDocumentEvents(docketId);
        } catch (error) {
            console.error('Erreur chargement documents:', error);
            this.renderDocuments('lta', docketId, []);
            this.renderDocuments('pod', docketId, []);
            this.setupDocumentEvents(docketId);
        }
    },

    renderDocuments(type, docketId, documents) {
        const container = document.getElementById(`${type}-documents`);
        if (!container) return;

        container.innerHTML = '';

        if (!documents.length) {
            container.innerHTML = `
                <div class="text-gray-500 text-center py-6">
                    <i class="fas fa-file text-2xl mb-2 text-gray-300"></i>
                    <div>Aucun document ${type.toUpperCase()}</div>
                </div>
            `;
            return;
        }

        documents.forEach(doc => {
            const fileName = Utils.sanitizeString(doc.fileName || doc.filename || doc.name || 'document');
            const downloadUrl = API.buildDownloadUrl(docketId, type.toUpperCase(), fileName);

            const documentRow = document.createElement('div');
            documentRow.className = 'flex items-center justify-between p-3 border rounded-lg bg-white hover:shadow-md transition-shadow';

            documentRow.innerHTML = `
                <div class="flex items-center gap-3">
                    <i class="fas fa-file-alt text-blue-500"></i>
                    <div class="min-w-0">
                        <div class="font-medium text-sm truncate">${fileName}</div>
                        <div class="text-xs text-gray-500">${Utils.formatDate(doc.uploadedAt || doc.createdAt)}</div>
                    </div>
                </div>
                <div class="flex items-center gap-2">
                    <a href="${downloadUrl}" class="px-2 py-1 text-xs bg-blue-100 text-blue-700 rounded hover:bg-blue-200" title="Télécharger">
                        <i class="fas fa-download"></i>
                    </a>
                    <button class="delete-doc-btn px-2 py-1 text-xs bg-red-100 text-red-700 rounded hover:bg-red-200" 
                            data-type="${type.toUpperCase()}" data-filename="${fileName}" title="Supprimer">
                        <i class="fas fa-trash"></i>
                    </button>
                </div>
            `;

            container.appendChild(documentRow);
        });
    },

    setupDocumentEvents(docketId) {
        // Upload
        const ltaButton = document.getElementById('btn-upload-lta');
        const podButton = document.getElementById('btn-upload-pod');
        const ltaFileInput = document.getElementById('lta-file');
        const podFileInput = document.getElementById('pod-file');

        if (ltaButton && ltaFileInput) {
            ltaButton.addEventListener('click', () => ltaFileInput.click());
            ltaFileInput.addEventListener('change', (e) => this.handleDocumentUpload(e, docketId, 'LTA'));
        }

        if (podButton && podFileInput) {
            podButton.addEventListener('click', () => podFileInput.click());
            podFileInput.addEventListener('change', (e) => this.handleDocumentUpload(e, docketId, 'POD'));
        }

        // Suppression
        document.querySelectorAll('.delete-doc-btn').forEach(button => {
            button.addEventListener('click', (e) => this.handleDocumentDelete(e, docketId));
        });

        // Drag & Drop
        this.setupDragAndDrop(docketId);
    },

    setupDragAndDrop(docketId) {
        ['lta-documents', 'pod-documents'].forEach(containerId => {
            const container = document.getElementById(containerId);
            if (!container) return;

            container.addEventListener('dragover', (e) => {
                e.preventDefault();
                container.classList.add('dragover');
            });

            container.addEventListener('dragleave', (e) => {
                e.preventDefault();
                container.classList.remove('dragover');
            });

            container.addEventListener('drop', (e) => {
                e.preventDefault();
                container.classList.remove('dragover');

                const files = [...e.dataTransfer.files];
                if (files.length) {
                    const documentType = containerId.includes('lta') ? 'LTA' : 'POD';
                    files.forEach(file => this.uploadDocument(docketId, file, documentType));
                }
            });
        });
    },

    handleDocumentUpload(event, docketId, type) {
        const file = event.target.files[0];
        if (file) this.uploadDocument(docketId, file, type);
        event.target.value = '';
    },

    async uploadDocument(docketId, file, type) {
        try {
            Utils.showLoading();
            await API.uploadDocument(docketId, file, type);
            Utils.toast(`Document ${type} uploadé avec succès`);
            await this.loadDocuments(docketId);
        } catch (error) {
            Utils.handleError(error, `upload ${type}`);
        } finally {
            Utils.hideLoading();
        }
    },

    async handleDocumentDelete(event, docketId) {
        const button = event.currentTarget;
        const type = button.dataset.type;
        const filename = button.dataset.filename;

        if (!confirm('Supprimer ce document ?')) return;

        try {
            Utils.showLoading();
            await API.deleteDocument(docketId, type, filename);
            Utils.toast('Document supprimé');
            await this.loadDocuments(docketId);
        } catch (error) {
            Utils.handleError(error, 'suppression document');
        } finally {
            Utils.hideLoading();
        }
    },

    // Fermer le modal de détails
    closeDetailsModal() {
        const modal = document.getElementById('modal-details');
        if (modal) modal.classList.add('hidden');
        this.currentDocketId = null;
    }
};

// Export du module
window.Details = Details;
