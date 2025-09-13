// app.js
// تبديل نص زر في المودال حسب الحالة (Ajouter / Mettre à jour)
document.addEventListener('shown.bs.modal', e => {
    const modal = e.target;
    const title = modal.querySelector('[data-title]');
    const submit = modal.querySelector('[data-submit]');
    if (!title || !submit) return;
    submit.textContent = (title.textContent.includes('Modifier')) ? 'METTRE À JOUR' : 'AJOUTER';
});
