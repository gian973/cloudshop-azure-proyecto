"""Prueba HTTP de la compra contra Docker Compose y MySQL."""

import argparse
import http.client
import http.cookiejar
import json
from pathlib import Path
import re
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request


def client():
    return urllib.request.build_opener(
        urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar())
    )


def request(opener, base, path, values=None):
    data = None if values is None else urllib.parse.urlencode(values).encode()
    with opener.open(base + path, data=data, timeout=20) as response:
        return response.status, response.geturl(), response.read().decode("utf-8")


def field(html, name):
    match = re.search(r'name="' + re.escape(name) + r'"\s+value="([^"]+)"', html)
    if not match:
        raise AssertionError(f"Falta el campo {name}")
    return match.group(1)


def form(opener, base, get_path, post_path, values):
    status, _, html = request(opener, base, get_path)
    assert status == 200, (get_path, status)
    values["_csrf"] = field(html, "_csrf")
    return request(opener, base, post_path, values)


def account(opener, base, email):
    status, url, _ = form(opener, base, "/register", "/register", {
        "fullName": "Cliente Demo", "email": email, "password": "SecurePass123!"
    })
    assert status == 200 and "/login" in url, (status, url)
    status, url, _ = form(opener, base, "/login", "/login", {
        "email": email, "password": "SecurePass123!"
    })
    assert status == 200 and "/catalog" in url, (status, url)


def assert_paid(opener, base, order_id):
    status, _, body = request(opener, base, "/api/orders/" + order_id)
    assert status == 200, status
    order = json.loads(body)
    assert str(order["id"]) == order_id and order["status"] == "PAID", (order["id"], order["status"])


def wait_for_readiness(opener, base, timeout=120):
    deadline = time.monotonic() + timeout
    while True:
        try:
            health, _, _ = request(opener, base, "/actuator/health/readiness")
            if health == 200:
                return
        except (urllib.error.URLError, TimeoutError, ConnectionError, http.client.HTTPException):
            pass
        if time.monotonic() >= deadline:
            raise AssertionError("La aplicación no recuperó salud tras reiniciar")
        time.sleep(2)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", required=True)
    parser.add_argument("--restart", action="store_true")
    parser.add_argument("--session-file", help="Ruta local temporal para verificar sesión tras reinicio externo")
    args = parser.parse_args()
    base = args.base_url.rstrip("/")
    buyer, stranger = client(), client()
    suffix = str(time.time_ns())
    account(buyer, base, "buyer" + suffix + "@example.com")
    account(stranger, base, "stranger" + suffix + "@example.com")

    _, _, catalog = request(buyer, base, "/catalog")
    product_id = field(catalog, "productId")
    status, url, _ = request(buyer, base, "/cart/items", {
        "productId": product_id, "quantity": "2", "_csrf": field(catalog, "_csrf")
    })
    assert status == 200 and "/cart" in url, (status, url)
    status, url, _ = form(buyer, base, "/addresses/new", "/addresses", {
        "alias": "Casa", "street": "Calle Demo 1", "district": "Miraflores",
        "city": "Lima", "department": "Lima", "makeDefault": "true"
    })
    assert status == 200 and "/checkout" in url, (status, url)
    _, _, checkout = request(buyer, base, "/checkout")
    token = field(checkout, "checkoutToken")
    address_id = re.search(r'<option value="(\d+)"', checkout)
    assert address_id, "No se encontró la dirección"
    values = {"addressId": address_id.group(1), "checkoutToken": token,
              "_csrf": field(checkout, "_csrf")}
    status, order_url, order_html = request(buyer, base, "/checkout", values)
    assert status == 200 and "/orders/" in order_url, (status, order_url)
    order_id = order_url.rstrip("/").split("/")[-1]
    duplicate_status, duplicate_url, _ = request(buyer, base, "/checkout", values)
    assert duplicate_status == 200 and duplicate_url == order_url

    try:
        request(stranger, base, "/orders/" + order_id)
        raise AssertionError("Otro usuario pudo abrir el pedido")
    except urllib.error.HTTPError as error:
        assert error.code == 403, error.code

    csrf = field(order_html, "_csrf")
    payment_values = {"_csrf": csrf}
    paid_status, _, _ = request(buyer, base,
        "/orders/" + order_id + "/demo-payment", payment_values)
    assert paid_status == 200, paid_status
    assert_paid(buyer, base, order_id)
    repeat_status, _, _ = request(buyer, base,
        "/orders/" + order_id + "/demo-payment", payment_values)
    assert repeat_status == 200, repeat_status
    assert_paid(buyer, base, order_id)

    result = {"registration_login": 200, "cart_checkout": status,
              "duplicate_checkout": duplicate_status, "other_user_order": 403,
              "payment": paid_status, "duplicate_payment": repeat_status,
              "order_id": order_id}
    if args.session_file:
        jar = next(handler.cookiejar for handler in buyer.handlers
                   if isinstance(handler, urllib.request.HTTPCookieProcessor))
        session_cookie = next(cookie.value for cookie in jar if cookie.name == "SESSION")
        Path(args.session_file).write_text(json.dumps({"session": session_cookie,
                                                      "order_id": order_id}), encoding="utf-8")
    if args.restart:
        start = time.monotonic()
        subprocess.run(["docker", "compose", "restart", "app"], check=True)
        wait_for_readiness(buyer, base)
        status, url, _ = request(buyer, base, "/orders/" + order_id)
        assert status == 200 and url.rstrip("/").endswith("/orders/" + order_id), (status, url)
        assert_paid(buyer, base, order_id)
        result["session_after_restart"] = status
        result["restart_recovery_seconds"] = round(time.monotonic() - start, 1)
    print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
