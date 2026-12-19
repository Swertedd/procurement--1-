const es = new EventSource('/api/reports/stream', { withCredentials: true });
es.addEventListener('report-ready', e => console.log('ПОЛУЧЕНО (report-ready):', JSON.parse(e.data)));
es.addEventListener('delivery-overdue', e => console.log('ПРОСРОЧКА ПОСТАВКИ:', JSON.parse(e.data)));
es.onerror = err => console.error('ОШИБКА:', err);
