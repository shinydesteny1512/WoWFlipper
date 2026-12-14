import { Link, useLoaderData } from "react-router";
import { api } from "../../api/client";
import type { ItemGroupPage, ItemPage as ItemPageData, MarketCategory } from "../../types";
import { MarketTable } from "../../shared/ui/MarketTable";
import { displayClassName, displaySubclassName } from "../../shared/ui/categoryLabels";
export async function marketLoader({ request }: { request: Request }) {
  const url = new URL(request.url);
  const params = new URLSearchParams();
  for (const key of ["q", "classId", "subclassId", "sort", "page", "view"]) {
    const value = url.searchParams.get(key);
    if (value) params.set(key, value);
  }
  const view = params.get("view") === "individual" ? "individual" : "grouped";
  const itemsRequest = view === "grouped" ? api.itemGroups(params, request.signal) : api.items(params, request.signal);
  const [items, categories] = await Promise.all([itemsRequest, api.categories()]);
  return { items, categories, params, view };
}

export function MarketPage() {
  const { items, categories, params, view } = useLoaderData() as {
    items: ItemPageData | ItemGroupPage; categories: MarketCategory[]; params: URLSearchParams;
    view: "grouped" | "individual";
  };
  const url = new URLSearchParams(params);
  const selectedClass = Number(url.get("classId"));
  const selectedSubclass = Number(url.get("subclassId"));
  const individualItems = "items" in items ? items.items : [];
  const groups = "groups" in items ? items.groups : undefined;

  return <>
    <section className="page-heading">
      <div>
        <div className="eyebrow">MARKET OVERVIEW</div>
        <h1>Browse market</h1>
        <p>Realm prices organized by WoW auction house categories.</p>
      </div>
      <span className="result-count">
        {items.total.toLocaleString("en-US")} {view === "grouped" ? "item groups" : "items"}
      </span>
    </section>
    <div className="market-layout">
      <aside className="category-panel">
        <h2>Categories</h2>
        <Link className={!selectedClass ? "category-link selected" : "category-link"}
          to={marketCategoryUrl(url)}>All categories</Link>
        {Array.from(new Map(categories.map((category) => [category.classId, category.className])).entries())
          .map(([id, name]) => <div key={id} className="category-group">
            <Link className={selectedClass === id ? "category-link selected" : "category-link"}
              to={marketCategoryUrl(url, id)}>{displayClassName(id, name)}</Link>
            {selectedClass === id && categories.filter((category) => category.classId === id)
              .map((category) => <Link key={category.subclassId}
                className={selectedSubclass === category.subclassId ? "subcategory-link selected" : "subcategory-link"}
                to={marketCategoryUrl(url, id, category.subclassId)}>
                {displaySubclassName(id, category.subclassId, category.subclassName)}
              </Link>)}
          </div>)}
      </aside>
      <section className="content-card market-card">
        <form className="market-toolbar" method="get">
          <label className="search-box">
            <span>⌕</span>
            <input type="search" name="q" defaultValue={url.get("q") ?? ""}
              placeholder="Search items …" aria-label="Search items"/>
            {selectedClass > 0 && <input type="hidden" name="classId" value={selectedClass}/>}
            {selectedSubclass > 0 && <input type="hidden" name="subclassId" value={selectedSubclass}/>}
          </label>
          <select name="sort" defaultValue={url.get("sort") ?? "name"} aria-label="Sort order">
            <option value="name">Name</option>
            <option value="price_asc">Price: low to high</option>
            <option value="price_desc">Price: high to low</option>
            <option value="quantity_desc">Availability</option>
          </select>
          <select name="view" defaultValue={view} aria-label="Market display">
            <option value="grouped">Grouped by item</option>
            <option value="individual">Individual variants</option>
          </select>
          <button className="button button--quiet" type="submit">Apply</button>
        </form>
        <MarketTable items={individualItems} groups={groups}/>
        {items.total > items.size && <div className="pagination">
          <span>Page {items.page + 1} of {Math.ceil(items.total / items.size)}</span>
          <div>
            <Link className={items.page === 0 ? "button button--quiet disabled" : "button button--quiet"}
              aria-disabled={items.page === 0} to={marketPageUrl(url, Math.max(items.page - 1, 0))}>Previous</Link>
            <Link className="button button--quiet" to={marketPageUrl(url, items.page + 1)}>Next</Link>
          </div>
        </div>}
      </section>
    </div>
  </>;
}

function marketPageUrl(params: URLSearchParams, page: number) {
  const next = new URLSearchParams(params);
  if (page === 0) next.delete("page"); else next.set("page", String(page));
  return `/market?${next.toString()}`;
}

function marketCategoryUrl(params: URLSearchParams, classId?: number, subclassId?: number) {
  const next = new URLSearchParams(params);
  next.delete("page");
  next.delete("classId");
  next.delete("subclassId");
  if (classId !== undefined) next.set("classId", String(classId));
  if (subclassId !== undefined) next.set("subclassId", String(subclassId));
  return next.size ? `/market?${next.toString()}` : "/market";
}
