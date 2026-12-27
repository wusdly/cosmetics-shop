const byId = id => document.getElementById(id);
const directoryNames = ['brands', 'categories'];
const archiveFilter = 'archived';
const historyTitle = 'История складских операций';
let productRequest = 0;
let historySku = '';

async function request(path, method = 'GET', data) {
    const options = { method };
    if (data !== undefined) {
        options.headers = { 'Content-Type': 'application/json' };
        options.body = JSON.stringify(data);
    }
    let response;
    try {
        response = await fetch('/api/' + path, options);
    } catch {
        throw new Error('Не удалось связаться с магазином.');
    }
    if (!response.headers.get('Content-Type')?.startsWith('application/json')) {
        throw new Error('Сервер вернул неожиданный ответ.');
    }
    const result = await response.json();
    if (!response.ok) throw new Error(result.message);
    return result;
}

async function action(work) {
    const status = byId('status');
    try {
        status.textContent = await work() || '';
        status.classList.remove('error');
    } catch (error) {
        status.textContent = error.message;
        status.classList.add('error');
    }
}

function button(label, work) {
    const element = document.createElement('button');
    element.type = 'button';
    element.className = 'quiet';
    element.textContent = label;
    element.addEventListener('click', () => action(work));
    return element;
}

function row(values) {
    const element = document.createElement('tr');
    for (const value of values) {
        const cell = element.insertCell();
        if (value instanceof Node) cell.append(value);
        else cell.textContent = value;
    }
    return element;
}

function showEmpty(table, columns, message) {
    const empty = row([message]);
    empty.firstElementChild.colSpan = columns;
    empty.className = 'empty';
    table.replaceChildren(empty);
}

function productRows(products) {
    if (!products.length) {
        showEmpty(byId('products'), 10, 'Товаров пока нет.');
        return;
    }
    byId('products').replaceChildren(...products.map(product => row([
        product.sku, product.name, product.brandId, product.categoryId, product.price,
        product.stock, product.minimumStock, product.availableForSale,
        product.archived ? 'В архиве' : 'Активен',
        product.archived ? button('История', async () => {
            historySku = product.sku;
            await loadHistory();
            byId('history-title').scrollIntoView({ block: 'center' });
        }) : button('Удалить', async () => {
            if (!confirm('Исключить товар из каталога?')) return;
            const result = await request('products/' + encodeURIComponent(product.sku), 'DELETE');
            await loadProducts();
            if (byId('filter').value) await updateProductTotal();
            return result.message;
        })
    ])));
}

async function loadProducts() {
    const filter = byId('filter').value;
    setArchiveView(filter === archiveFilter);
    byId('search').elements.sku.value = '';
    await showProducts(filter ? 'products?filter=' + filter : 'products');
}

async function showProducts(path, single = false) {
    const current = ++productRequest;
    const result = await request(path);
    if (current === productRequest) {
        if (path === 'products') byId('total-products').textContent = result.length;
        if (single) setArchiveView(result.archived);
        productRows(single ? [result] : result);
    }
}

function setArchiveView(archived) {
    for (const button of byId('movement').querySelectorAll('button')) button.disabled = archived;
    byId('archive-movement-note').hidden = !archived;
}

async function updateProductTotal() {
    byId('total-products').textContent = (await request('products')).length;
}

function directoryRows(name, entries) {
    byId(name).replaceChildren(...entries.map(entry => {
        const element = document.createElement('li');
        element.append(entry.id + ' — ' + entry.name + ' ', button('Удалить', async () => {
            const result = await request(name + '/' + encodeURIComponent(entry.id), 'DELETE');
            await loadDirectory(name);
            return result.message;
        }));
        return element;
    }));
}

async function loadDirectory(name) {
    const entries = await request(name);
    directoryRows(name, entries);
    byId('total-' + name).textContent = entries.length;
    const field = name === 'brands' ? 'brandId' : 'categoryId';
    const form = byId('add-product');
    const select = form.elements[field];
    const previous = select.value;
    select.replaceChildren(new Option('Выберите из списка', ''), ...entries.map(entry => new Option(entry.name, entry.id)));
    if (entries.some(entry => entry.id === previous)) select.value = previous;
    const missing = form.elements.brandId.options.length < 2 || form.elements.categoryId.options.length < 2;
    form.querySelector('button').disabled = missing;
    byId('product-prerequisites').hidden = !missing;
}

async function loadHistory() {
    const history = await request('stock-movements');
    const entries = historySku ? history.filter(entry => entry.productSku === historySku) : history;
    byId('history-title').textContent = historySku ? historyTitle + ' · ' + historySku : historyTitle;
    byId('all-history').hidden = !historySku;
    if (!entries.length) {
        showEmpty(byId('history'), 6, 'Складских операций пока нет.');
        return;
    }
    byId('history').replaceChildren(...entries.map(entry => row([
        new Date(entry.occurredAt).toLocaleString('ru-RU'), entry.productSku,
        entry.type === 'SALE' ? 'Продажа' : 'Пополнение', entry.quantity, entry.stockBefore, entry.stockAfter
    ])));
}

function onSubmit(form, work) {
    form.addEventListener('submit', event => {
        event.preventDefault();
        const data = Object.fromEntries(new FormData(form));
        action(() => work(data, event.submitter?.value));
    });
}

onSubmit(byId('search'), async ({ sku }) => {
    if (!sku.trim()) return loadProducts();
    byId('filter').value = '';
    await showProducts('products/' + encodeURIComponent(sku.trim()) + '?includeArchived=true', true);
});
onSubmit(byId('add-product'), async data => {
    for (const field of ['price', 'stock', 'minimumStock']) data[field] = Number(data[field]);
    await request('products', 'POST', data);
    byId('add-product').reset();
    byId('filter').value = '';
    await loadProducts();
    return 'Товар добавлен.';
});
onSubmit(byId('movement'), async ({ sku, quantity }, operation) => {
    if (byId('movement').querySelector('button').disabled) return 'Архивные товары нельзя продавать или пополнять.';
    if (operation !== 'sales' && operation !== 'restocks') return 'Выберите складскую операцию.';
    await request('products/' + encodeURIComponent(sku.trim()) + '/' + operation, 'POST', {
        quantity: Number(quantity)
    });
    await Promise.all([loadProducts(), loadHistory()]);
    return operation === 'sales' ? 'Продажа проведена.' : 'Запас пополнен.';
});
for (const form of document.querySelectorAll('[data-directory]')) {
    const name = form.dataset.directory;
    onSubmit(form, async (data, operation) => {
        if (operation === 'find') {
            directoryRows(name, [await request(name + '/' + encodeURIComponent(data.id.trim()))]);
        } else {
            if (operation === 'add') {
                await request(name, 'POST', data);
                await loadDirectory(name);
                form.reset();
                return name === 'brands' ? 'Бренд добавлен.' : 'Категория добавлена.';
            }
            await loadDirectory(name);
        }
    });
}

byId('all-history').addEventListener('click', () => action(async () => {
    historySku = '';
    await loadHistory();
}));
byId('filter').addEventListener('change', () => action(loadProducts));
byId('refresh').addEventListener('click', () => action(async () => {
    await Promise.all([loadProducts(), loadHistory(), ...directoryNames.map(loadDirectory)]);
    if (byId('filter').value) await updateProductTotal();
    return 'Данные обновлены.';
}));
action(async () => {
    await Promise.all([loadProducts(), loadHistory(), ...directoryNames.map(loadDirectory)]);
});
