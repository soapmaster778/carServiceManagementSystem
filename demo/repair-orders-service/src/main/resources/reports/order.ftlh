<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/><style><#include "style.ftlh"></style></head><body>
<h1>${title}</h1>
<p class="meta">Автосервіс · Створено: ${generated}</p>
<p>Замовлення № ${order.id?c}</p>
<p>Клієнт: ${order.customer}<br/>Телефон: ${order.phone}<br/>Дата прийому: ${order.created}</p>
<table><thead><tr><th>Автомобіль</th><th>Номер</th><th>Опис робіт</th><th>Статус</th></tr></thead>
<tbody><tr><td>${order.car}</td><td>${order.plate}</td><td>${order.description}</td><td>${order.status}</td></tr></tbody></table>
<p class="summary">Усього замовлень: ${total?c}</p>
<p class="meta">Вартість ремонту визначається окремо.</p>
</body></html>
