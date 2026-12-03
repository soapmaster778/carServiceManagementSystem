<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><meta charset="UTF-8"/><style><#include "style.ftlh"></style></head><body>
<h1>Звіт про замовлення автосервісу</h1><p class="meta">Сформовано: ${generated}</p>
<table><thead><tr><th>№</th><th>Клієнт</th><th>Автомобіль</th><th>Номер</th><th>Статус</th><th>Дата</th></tr></thead><tbody>
<#list orders as order><tr><td>${order.id?c}</td><td>${order.customer}</td><td>${order.car}</td><td>${order.plate}</td><td>${order.status}</td><td>${order.created}</td></tr></#list>
</tbody></table><p class="summary">Усього замовлень: ${count?c}</p>
</body></html>
