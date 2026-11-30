"""Verify a fresh Compose deployment. Creates one COD order in the selected test store."""

import json
import os
import re

from smoke_test import client, first_variant, login, post, request


def main():
    browser = client()
    _, health = request(browser, "/actuator/health")
    assert json.loads(health)["status"] == "UP"
    login(browser, os.environ["ADMIN_USERNAME"], os.environ["ADMIN_PASSWORD"])
    path, _ = request(browser, "/admin")
    assert path.rstrip("/") == "/admin"
    _, page = request(browser, "/products/1")
    variant, stock = first_variant(page)
    assert stock > 0
    post(browser, "/cart/add", page, variantId=variant, quantity=1)
    _, checkout = request(browser, "/checkout")
    assert 'value="QR"' not in checkout
    fields = dict(recipientName="Compose QA", phone="0901234567",
                  shippingAddress="120 Nguyen Hue", paymentMethod="COD")
    rejected_path, checkout = post(browser, "/checkout/place-order", checkout,
                                   **dict(fields, paymentMethod="QR"))
    assert rejected_path == "/checkout/place-order" and "QR mô phỏng" in checkout
    path, _ = post(browser, "/checkout/place-order", checkout, **fields)
    match = re.fullmatch(r"/checkout/success/(\d+)", path)
    assert match, path
    order_id = match.group(1)
    path, _ = post(browser, "/checkout/place-order", checkout, **fields)
    assert path == f"/orders/{order_id}", path
    print(f"Health UP, admin login OK, COD order {order_id}, duplicate returned same order")


if __name__ == "__main__":
    main()
