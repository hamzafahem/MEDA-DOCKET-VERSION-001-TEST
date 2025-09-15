/* ===== MODULE DASHBOARD ===== */

const Dashboard = {
    // Initialisation du dashboard
    init() {
        this.createStatsCards();
        this.setupEventListeners();
        this.loadStats();

        // Auto-refresh des statistiques
        this.startAutoRefresh();
    },

    // Créer les cartes de statistiques
    createStatsCards() {
        const container = document.getElementById('stats-container');
        if (!container) return;

        const statsConfig = [
            {
                id: 'stat-total',
                label: 'Total',
                icon: 'fas fa-database',
                gradient: 'from-gray-500 to-gray-700'
            },
            {
                id: 'stat-shipped',
                label: 'Shipped',
                icon: 'fas fa-shipping-fast',
                gradient: 'from-indigo-500 to-indigo-600'
            },
            {
                id: 'stat-arrived',
                label: 'Arrived',
                icon: 'fas fa-plane-arrival',
                gradient: 'from-purple-500 to-purple-600'
            },
            {
                id: 'stat-transfer',
                label: 'Transfer',
                icon: 'fas fa-people-carry-box',
                gradient: 'from-amber-500 to-amber-600'
            },
            {
                id: 'stat-cleared',
                label: 'Cleared',
                icon: 'fas fa-check-double',
                gradient: 'from-teal-500 to-teal-600'
            },
            {
                id: 'stat-delivered',
                label: 'Delivered',
                icon: 'fas fa-check-circle',
                gradient: 'from-green-500 to-green-600'
            }
        ];

        container.innerHTML = '';

        statsConfig.forEach(config => {
            const card = document.createElement('div');
            card.className = 'glass rounded-2xl p-6 card-hover';

            card.innerHTML = `
                <div class="flex items-center justify-between">
                    <div>
                        <p class="text-gray-600 text-sm font-medium">${config.label}</p>
                        <p id="${config.id}" class="text-3xl font-bold text-gray-800 mt-1 stat-number">
                            <span class="loading-dots">Chargement</span>
                        </p>
                    </div>
                    <div class="w-16 h-16 bg-gradient-to-br ${config.gradient} rounded-2xl grid place-items-center shadow-lg">
                        <i class="${config.icon} text-white text-xl"></i>
                    </div>
                </div>
            `;

            container.appendChild(card);
        });
    },

    // Configuration des événements
    setupEventListeners() {
        const refreshButton = document.getElementById('manual-refresh');
        if (refreshButton) {
            refreshButton.addEventListener('click', () => {
                this.loadStats();
            });
        }

        // Écouter les changements de section
        window.addEventListener('sectionChanged', (event) => {
            if (event.detail.section === 'dashboard') {
                this.loadStats();
            }
        });
    },

    // Charger les statistiques
    async loadStats() {
        try {
            Utils.showLoading();
            const stats = await API.fetchStats();

            if (stats) {
                State.StateManager.updateStats(stats);

                // Vérifier s'il y a de nouveaux dossiers
                this.checkForNewDockets(stats);
            }
        } catch (error) {
            console.error('Erreur chargement stats:', error);
            this.showDemoStats();
            Utils.toast('Mode démonstration - API non disponible', 'info');
        } finally {
            Utils.hideLoading();
        }
    },

    // Afficher des statistiques de démonstration
    showDemoStats() {
        const demoStats = {
            totalDockets: Math.floor(Math.random() * 500) + 100,
            shippedDockets: Math.floor(Math.random() * 150) + 20,
            arrivedDockets: Math.floor(Math.random() * 80) + 15,
            transferDockets: Math.floor(Math.random() * 60) + 10,
            clearedDockets: Math.floor(Math.random() * 40) + 8,
            deliveredDockets: Math.floor(Math.random() * 200) + 50
        };

        State.StateManager.updateStats(demoStats);
    },

    // Vérifier les nouveaux dossiers
    checkForNewDockets(newStats) {
        const oldTotal = State.appState.lastTotalDockets || 0;
        const newTotal = parseInt(newStats.totalDockets) || 0;

        if (oldTotal > 0 && newTotal > oldTotal) {
            const newCount = newTotal - oldTotal;
            Utils.toast(`${newCount} nouveau(x) dossier(s) ajouté(s)`, 'info');
        }

        State.appState.lastTotalDockets = newTotal;
    },

    // Démarrer le rafraîchissement automatique
    startAutoRefresh() {
        // Rafraîchir toutes les 30 secondes si on est sur le dashboard
        this.refreshInterval = setInterval(() => {
            if (State.appState.currentSection === 'dashboard' && !document.hidden) {
                this.loadStats();
            }
        }, 30000);
    },

    // Arrêter le rafraîchissement automatique
    stopAutoRefresh() {
        if (this.refreshInterval) {
            clearInterval(this.refreshInterval);
            this.refreshInterval = null;
        }
    },

    // Créer un graphique simple (placeholder)
    createChart() {
        // Placeholder pour futurs graphiques
        console.log('Graphiques à implémenter');
    }
};

// Export du module
window.Dashboard = Dashboard;