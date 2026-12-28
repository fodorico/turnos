"""Products sold at the counter, alone or with a booking."""

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select, update

from app.api.toolbox import record_move
from app.auth import CurrentUser, DbSession, OwnerUser
from app.models import Booking, Product, ProductSale
from app.schemas import (
    ErrorRead,
    ProductCreate,
    ProductRead,
    ProductSaleCreate,
    ProductSaleRead,
    ProductUpdate,
)

router = APIRouter(tags=["products"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


async def _product(db: DbSession, business_id: int, product_id: int) -> Product:
    product = await db.scalar(
        select(Product).where(Product.id == product_id, Product.business_id == business_id)
    )
    if product is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "product_not_found")
    return product


@router.get("/api/products")
async def list_products(user: CurrentUser, db: DbSession) -> list[ProductRead]:
    """Every product, active ones first, by name."""
    items = await db.scalars(
        select(Product)
        .where(Product.business_id == user.business_id)
        .order_by(Product.is_active.desc(), Product.name)
    )
    return [ProductRead.model_validate(item) for item in items]


@router.post(
    "/api/products", status_code=status.HTTP_201_CREATED, responses={403: {"model": ErrorRead}}
)
async def create_product(body: ProductCreate, user: OwnerUser, db: DbSession) -> ProductRead:
    product = Product(business_id=user.business_id, **body.model_dump())
    db.add(product)
    await db.commit()
    return ProductRead.model_validate(product)


@router.patch("/api/products/{product_id}", responses=NOT_FOUND)
async def update_product(
    product_id: int, body: ProductUpdate, user: OwnerUser, db: DbSession
) -> ProductRead:
    """Rename it, change its price or stock, stop counting stock, or turn it off."""
    product = await _product(db, user.business_id, product_id)
    changes = body.model_dump(exclude_unset=True, exclude_none=True)
    if changes.pop("track_stock", None) is False:
        product.stock = None
        changes.pop("stock", None)
    for field, value in changes.items():
        setattr(product, field, value)
    await db.commit()
    return ProductRead.model_validate(product)


@router.post(
    "/api/product-sales",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def sell_product(
    body: ProductSaleCreate, user: CurrentUser, db: DbSession
) -> ProductSaleRead:
    """Record products sold at the counter; it lowers the stock where the business counts it.
    409 `out_of_stock` when there aren't enough, `product_inactive` for a product turned off."""
    product = await _product(db, user.business_id, body.product_id)
    if not product.is_active:
        raise HTTPException(status.HTTP_409_CONFLICT, "product_inactive")
    if body.booking_id is not None:
        owned = await db.scalar(
            select(Booking.id).where(
                Booking.id == body.booking_id, Booking.business_id == user.business_id
            )
        )
        if owned is None:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    if product.stock is not None:
        # One statement, so two sales at once can't sell the same last unit.
        taken = await db.execute(
            update(Product)
            .where(Product.id == product.id, Product.stock >= body.quantity)
            .values(stock=Product.stock - body.quantity)
        )
        if taken.rowcount == 0:  # type: ignore[attr-defined]
            raise HTTPException(status.HTTP_409_CONFLICT, "out_of_stock")
        record_move(db, product, -body.quantity, "sale", user.full_name or user.email)
    sale = ProductSale(
        business_id=user.business_id,
        product_id=product.id,
        booking_id=body.booking_id,
        quantity=body.quantity,
        unit_price_minor=product.price_minor,
        method=body.method,
        taken_by=user.id,
    )
    db.add(sale)
    await db.commit()
    return ProductSaleRead.model_validate(sale)


@router.delete(
    "/api/product-sales/{sale_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}},
)
async def undo_sale(sale_id: int, user: OwnerUser, db: DbSession) -> None:
    """Undo a sale recorded by mistake; the units go back to the stock."""
    sale = await db.scalar(
        select(ProductSale).where(
            ProductSale.id == sale_id, ProductSale.business_id == user.business_id
        )
    )
    if sale is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "sale_not_found")
    await db.execute(
        update(Product)
        .where(Product.id == sale.product_id, Product.stock.is_not(None))
        .values(stock=Product.stock + sale.quantity)
    )
    product = await db.get(Product, sale.product_id)
    if product is not None and product.stock is not None:
        record_move(db, product, sale.quantity, "undo", user.full_name or user.email)
    await db.delete(sale)
    await db.commit()
