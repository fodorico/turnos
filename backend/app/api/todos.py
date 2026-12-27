"""The team's to-dos: things to do that aren't bookings, with whom and by when."""

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.auth import CurrentUser, DbSession
from app.bookings import now
from app.models import Resource, Todo
from app.schemas import ErrorRead, TodoCreate, TodoRead, TodoUpdate

router = APIRouter(prefix="/api/todos", tags=["todos"])
NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


async def _owned(db: DbSession, business_id: int, todo_id: int) -> Todo:
    todo = await db.scalar(select(Todo).where(Todo.id == todo_id, Todo.business_id == business_id))
    if todo is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "todo_not_found")
    return todo


@router.get("")
async def list_todos(user: CurrentUser, db: DbSession) -> list[TodoRead]:
    """Open ones first (soonest due first, those without a date after), then the last 20 done."""
    open_rows = await db.scalars(
        select(Todo)
        .where(Todo.business_id == user.business_id, Todo.done_at.is_(None))
        .order_by(Todo.due_on.is_(None), Todo.due_on, Todo.id)
    )
    done_rows = await db.scalars(
        select(Todo)
        .where(Todo.business_id == user.business_id, Todo.done_at.is_not(None))
        .order_by(Todo.done_at.desc())
        .limit(20)
    )
    return [TodoRead.model_validate(t) for t in [*open_rows, *done_rows]]


@router.post("", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def create_todo(body: TodoCreate, user: CurrentUser, db: DbSession) -> TodoRead:
    if body.resource_id is not None:
        found = await db.scalar(
            select(Resource.id).where(
                Resource.id == body.resource_id, Resource.business_id == user.business_id
            )
        )
        if found is None:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    todo = Todo(business_id=user.business_id, **body.model_dump())
    db.add(todo)
    await db.commit()
    return TodoRead.model_validate(todo)


@router.patch("/{todo_id}", responses=NOT_FOUND)
async def update_todo(todo_id: int, body: TodoUpdate, user: CurrentUser, db: DbSession) -> TodoRead:
    """Mark it done (or not) or change its words."""
    todo = await _owned(db, user.business_id, todo_id)
    if body.done is not None:
        todo.done_at = (todo.done_at or now()) if body.done else None
    if body.text is not None:
        todo.text = body.text
    await db.commit()
    return TodoRead.model_validate(todo)


@router.delete("/{todo_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND)
async def delete_todo(todo_id: int, user: CurrentUser, db: DbSession) -> None:
    await db.delete(await _owned(db, user.business_id, todo_id))
    await db.commit()
