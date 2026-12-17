const byId = id => document.getElementById(id);
const directoryNames = ['brands', 'categories'];

async function request(path, method = 'GET', data) {
    const options = { method };
    if (data !== undefined) {
        options.headers = { 'Content-Type': 'application/json' };
        options.body = JSON.stringify(data);
    }
    const response = await fetch('/api/' + path, options);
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

function productRows(products) {
    byId('products').replaceChildren(...products.map(product => row([
        product.sku, product.name, product.brandId, product.categoryId, product.price,
        product.stock, product.minimumStock, product.availableForSale,
        button('Удалить', async () => {
            if (!confirm('Исключить товар из каталога?')) return;
            const result = await request('products/' + encodeURIComponent(product.sku), 'DELETE');
            await loadProducts();
            return result.message;
        })
    ])));
}

async function loadProducts() {
    const filter = byId('filter').value;
    productRows(await request(filter ? 'products?filter=' + filter : 'products'));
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
    const field = name === 'brands' ? 'brandId' : 'categoryId';
    byId('add-product').elements[field].replaceChildren(...entries.map(entry => new Option(entry.name, entry.id)));
}

async function loadHistory() {
    const entries = await request('stock-movements');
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
    productRows([await request('products/' + encodeURIComponent(sku.trim()))]);
});
onSubmit(byId('add-product'), async data => {
    for (const field of ['price', 'stock', 'minimumStock']) data[field] = Number(data[field]);
    await request('products', 'POST', data);
    byId('add-product').reset();
    await loadProducts();
    return 'Товар добавлен.';
});
onSubmit(byId('movement'), async ({ sku, quantity }, operation) => {
    await request('products/' + encodeURIComponent(sku.trim()) + '/' + operation, 'POST', {
        quantity: Number(quantity)
    });
    await Promise.all([loadProducts(), loadHistory()]);
    return 'Операция выполнена.';
});
for (const form of document.querySelectorAll('[data-directory]')) {
    const name = form.dataset.directory;
    onSubmit(form, async (data, operation) => {
        if (operation === 'find') {
            directoryRows(name, [await request(name + '/' + encodeURIComponent(data.id.trim()))]);
        } else {
            if (operation === 'add') await request(name, 'POST', data);
            await loadDirectory(name);
        }
    });
}

byId('filter').addEventListener('change', () => action(loadProducts));
byId('refresh').addEventListener('click', () => action(loadProducts));
action(async () => {
    await Promise.all([loadProducts(), loadHistory(), ...directoryNames.map(loadDirectory)]);
});
