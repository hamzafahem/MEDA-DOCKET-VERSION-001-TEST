package com.example.docket_medaf.Repository;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.example.docket_medaf.Dto.DataGridRequest;
import com.example.docket_medaf.Dto.DataGridRequest.AggregateSpec;
import com.example.docket_medaf.Dto.DataGridRequest.SortSpec;
import com.example.docket_medaf.Dto.DataGridResponse;
import com.example.docket_medaf.Dto.FilterNode;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Document;
import com.example.docket_medaf.Entity.Historique;
import com.example.docket_medaf.Entity.Status;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Order;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.*;

import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;

import jakarta.persistence.EntityManager;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocketQueryRepositoryImpl implements DocketQueryRepository {

    private final JPAQueryFactory qf;
    private final EntityManager em;

    // Field type registry
    private static final Map<String, Class<?>> FIELD_TYPES = Map.ofEntries(
            Map.entry("id", Long.class),
            Map.entry("docketNumber", String.class),
            Map.entry("sender", String.class),
            Map.entry("receiver", String.class),
            Map.entry("fromLocation", String.class),
            Map.entry("toLocation", String.class),
            Map.entry("flight", String.class),
            Map.entry("carrier", String.class),
            Map.entry("packageCount", Integer.class),
            Map.entry("weight", Double.class),
            Map.entry("status", String.class),
            Map.entry("createdAt", LocalDateTime.class),
            Map.entry("updatedAt", LocalDateTime.class),

            // Nested fields
            Map.entry("statusHistory.statusName", String.class),
            Map.entry("statusHistory.date", LocalDateTime.class),
            Map.entry("documents.type", String.class),
            Map.entry("documents.fileName", String.class),
            Map.entry("historiques.action", String.class),
            Map.entry("historiques.date", LocalDateTime.class));

    /*
     * ============================================================
     * Public API
     * ============================================================
     */
    @Override
    public DataGridResponse queryDockets(DataGridRequest req) {
        boolean isGroupByQuery = req.getGroupBy() != null && !req.getGroupBy().isEmpty();
        return isGroupByQuery ? executeGroupByQuery(req) : executeRegularQuery(req);
    }

    // لتسهيل الاستعمال مع DataSeeder

    public long count() {
        PathBuilder<Docket> d = new PathBuilder<>(Docket.class, "docket");
        Long c = qf.select(d.getNumber("id", Long.class).count()).from(d).fetchOne();
        return c == null ? 0L : c;
    }

    @Transactional
    public Docket save(Docket docket) {
        if (docket.getId() == null) {
            em.persist(docket);
            return docket;
        } else {
            return em.merge(docket);
        }
    }

    /*
     * ============================================================
     * Regular query (no group by)
     * ============================================================
     */
    private DataGridResponse executeRegularQuery(DataGridRequest req) {
        int page = Optional.ofNullable(req.getPage()).orElse(0);
        int size = Optional.ofNullable(req.getSize()).orElse(20);
        List<String> fields = Optional.ofNullable(req.getFields()).filter(l -> !l.isEmpty())
                .orElse(List.of("id", "docketNumber", "sender", "receiver", "status", "createdAt"));

        PathBuilder<Docket> d = new PathBuilder<>(Docket.class, "docket");
        Map<String, Path<?>> joins = new HashMap<>();

        JPAQuery<Tuple> query = qf.select(buildSelects(d, fields, joins).toArray(new Expression[0]))
                .from(d);

        applyJoinsToQuery(d, joins, query);

        BooleanExpression predicate = buildWherePredicate(d, joins, req);
        query.where(predicate);

        if (req.getSort() != null) {
            List<OrderSpecifier<?>> orders = buildOrders(d, joins, req.getSort());
            if (!orders.isEmpty())
                query.orderBy(orders.toArray(new OrderSpecifier[0]));
        }

        long total = countDockets(predicate, joins);

        query.offset((long) page * size).limit(size);

        List<Tuple> rows = query.fetch();
        List<Map<String, Object>> data = mapTuples(rows, fields);

        return new DataGridResponse(data, total, page, size);
    }

    /*
     * ============================================================
     * GroupBy / Aggregations
     * ============================================================
     */
    private DataGridResponse executeGroupByQuery(DataGridRequest req) {
        int page = Optional.ofNullable(req.getPage()).orElse(0);
        int size = Optional.ofNullable(req.getSize()).orElse(20);

        List<String> groupByFields = req.getGroupBy();
        List<AggregateSpec> aggregates = Optional.ofNullable(req.getAggregates()).orElse(List.of());

        PathBuilder<Docket> d = new PathBuilder<>(Docket.class, "docket");
        Map<String, Path<?>> joins = new HashMap<>();

        List<Expression<?>> selectExpressions = new ArrayList<>();
        List<String> resultFields = new ArrayList<>();
        // خريطة باش نعرفو expression الحقيقي لأي alias ديال aggregate
        Map<String, Expression<?>> aliasExpr = new HashMap<>();

        // group by fields
        for (String field : groupByFields) {
            Expression<?> e = resolveExpression(d, joins, field);
            selectExpressions.add(e);
            resultFields.add(field);
        }

        // aggregates
        for (AggregateSpec agg : aggregates) {
            Expression<?> aggExpr = buildAggregateExpression(d, joins, agg);
            String alias = agg.getAs() != null ? agg.getAs() : (agg.getFn().toLowerCase() + "_" + agg.getField());
            selectExpressions.add(Expressions.as(aggExpr, alias));
            resultFields.add(alias);
            aliasExpr.put(alias, aggExpr);
        }

        JPAQuery<Tuple> query = qf.select(selectExpressions.toArray(new Expression[0])).from(d);
        applyJoinsToQuery(d, joins, query);

        BooleanExpression predicate = buildWherePredicate(d, joins, req);
        query.where(predicate);

        // group by
        List<Expression<?>> groupByExprs = new ArrayList<>();
        for (String f : groupByFields)
            groupByExprs.add(resolveExpression(d, joins, f));
        query.groupBy(groupByExprs.toArray(new Expression[0]));

        // order
        if (req.getSort() != null) {
            List<OrderSpecifier<?>> orders = buildGroupByOrders(d, joins, req.getSort(), resultFields, aliasExpr);
            if (!orders.isEmpty())
                query.orderBy(orders.toArray(new OrderSpecifier[0]));
        }

        // count groups
        long total = countGroupByResults(d, joins, predicate, groupByExprs);

        query.offset((long) page * size).limit(size);

        List<Tuple> rows = query.fetch();
        List<Map<String, Object>> data = mapTuples(rows, resultFields);

        return new DataGridResponse(data, total, page, size);
    }

    /*
     * ============================================================
     * Joins / Count
     * ============================================================
     */
    private void applyJoinsToQuery(PathBuilder<Docket> d, Map<String, Path<?>> joins, JPAQuery<?> query) {
        for (Map.Entry<String, Path<?>> entry : joins.entrySet()) {
            String prefix = entry.getKey();
            Path<?> alias = entry.getValue();

            switch (prefix) {
                case "statusHistory" -> {
                    ListPath<Status, PathBuilder<Status>> path = d.getList("statusHistory", Status.class);
                    query.leftJoin(path, (PathBuilder<Status>) alias);
                }
                case "documents" -> {
                    ListPath<Document, PathBuilder<Document>> path = d.getList("documents", Document.class);
                    query.leftJoin(path, (PathBuilder<Document>) alias);
                }
                case "historiques" -> {
                    ListPath<Historique, PathBuilder<Historique>> path = d.getList("historiques", Historique.class);
                    query.leftJoin(path, (PathBuilder<Historique>) alias);
                }
                default -> {
                    /* ignore */ }
            }
        }
    }

    private long countDockets(BooleanExpression predicate, Map<String, Path<?>> joins) {
        PathBuilder<Docket> d = new PathBuilder<>(Docket.class, "docket");
        JPAQuery<Long> countQuery = qf.select(d.getNumber("id", Long.class).count()).from(d);
        applyJoinsToQuery(d, joins, countQuery);
        Long c = countQuery.where(predicate).fetchOne();
        return c == null ? 0L : c;
    }

    private long countGroupByResults(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            BooleanExpression predicate,
            List<Expression<?>> groupByExpressions) {
        JPAQuery<Tuple> countQuery = qf.select(groupByExpressions.toArray(new Expression[0])).from(d);
        applyJoinsToQuery(d, joins, countQuery);
        countQuery.where(predicate).groupBy(groupByExpressions.toArray(new Expression[0]));
        return countQuery.fetch().size();
    }

    /*
     * ============================================================
     * Where / Search / Filters
     * ============================================================
     */
    private BooleanExpression buildWherePredicate(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            DataGridRequest req) {
        BooleanExpression predicate = Expressions.TRUE.eq(Expressions.TRUE);

        if (req.getSearch() != null && req.getSearch().getQ() != null && req.getSearch().getFields() != null) {
            predicate = predicate
                    .and(buildSearchPredicate(d, joins, req.getSearch().getQ(), req.getSearch().getFields()));
        }

        if (req.getFilters() != null) {
            predicate = predicate.and(buildFilterPredicate(d, joins, req.getFilters()));
        }

        return predicate;
    }

    private List<Expression<?>> buildSelects(PathBuilder<Docket> d, List<String> fields, Map<String, Path<?>> joins) {
        return fields.stream().map(f -> resolveExpression(d, joins, f)).collect(Collectors.toList());
    }

    private List<Map<String, Object>> mapTuples(List<Tuple> tuples, List<String> fields) {
        List<Map<String, Object>> out = new ArrayList<>(tuples.size());
        for (Tuple t : tuples) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 0; i < fields.size(); i++)
                row.put(fields.get(i), t.get(i, Object.class));
            out.add(row);
        }
        return out;
    }

    /* ============== Orders (regular) ============== */
    private List<OrderSpecifier<?>> buildOrders(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            List<SortSpec> sort) {
        List<OrderSpecifier<?>> orders = new ArrayList<>();
        for (SortSpec s : sort) {
            if (s.getField() == null || s.getDir() == null)
                continue;
            Expression<?> e = resolveExpression(d, joins, s.getField());
            Order o = "DESC".equalsIgnoreCase(s.getDir()) ? Order.DESC : Order.ASC;
            if (e instanceof ComparableExpressionBase<?> ceb) {
                orders.add(new OrderSpecifier<>(o, ceb));
            } else if (e instanceof ComparableExpression<?> ce) {
                orders.add(new OrderSpecifier<>(o, ce));
            }
        }
        return orders;
    }

    /* ============== Orders (groupBy) ============== */
    private List<OrderSpecifier<?>> buildGroupByOrders(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            List<SortSpec> sort,
            List<String> validFields,
            Map<String, Expression<?>> aliasExpr) {
        List<OrderSpecifier<?>> orders = new ArrayList<>();
        for (SortSpec s : sort) {
            if (s.getField() == null || s.getDir() == null)
                continue;
            if (!validFields.contains(s.getField()))
                continue;

            Expression<?> e;
            // إذا كان اسم الحقل alias ديال aggregate استعمل الـ expression ديالو
            if (aliasExpr.containsKey(s.getField())) {
                e = aliasExpr.get(s.getField());
            } else {
                e = resolveExpression(d, joins, s.getField());
            }

            Order o = "DESC".equalsIgnoreCase(s.getDir()) ? Order.DESC : Order.ASC;

            if (e instanceof ComparableExpressionBase<?> ceb) {
                orders.add(new OrderSpecifier<>(o, ceb));
            } else if (e instanceof ComparableExpression<?> ce) {
                orders.add(new OrderSpecifier<>(o, ce));
            } else if (e instanceof NumberExpression<?> ne) {
                orders.add(new OrderSpecifier<>(o, ne));
            } else if (e instanceof StringExpression se) {
                orders.add(new OrderSpecifier<>(o, se));
            } else if (e instanceof DateTimeExpression<?> de) {
                orders.add(new OrderSpecifier<>(o, de));
            }
        }
        return orders;
    }

    /* ============== Aggregates ============== */
    private Expression<?> buildAggregateExpression(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            AggregateSpec agg) {
        String fn = agg.getFn().toUpperCase();
        String field = agg.getField();

        if ("COUNT".equals(fn)) {
            if (field == null || "*".equals(field)) {
                return d.getNumber("id", Long.class).count();
            } else {
                Expression<?> fieldExpr = resolveExpression(d, joins, field);
                if (fieldExpr instanceof SimpleExpression<?> se)
                    return se.count();
                return d.getNumber("id", Long.class).count();
            }
        }

        Expression<?> fieldExpr = resolveExpression(d, joins, field);

        return switch (fn) {
            case "SUM" -> (fieldExpr instanceof NumberExpression<?> ne)
                    ? ne.sum()
                    : Expressions.numberTemplate(Double.class, "0");
            case "AVG" -> (fieldExpr instanceof NumberExpression<?> ne)
                    ? ne.avg()
                    : Expressions.numberTemplate(Double.class, "0");
            case "MIN" -> {
                if (fieldExpr instanceof NumberExpression<?> ne)
                    yield ne.min();
                if (fieldExpr instanceof ComparableExpressionBase<?> ce)
                    yield ce.min();
                if (fieldExpr instanceof StringExpression se)
                    yield se.min();
                if (fieldExpr instanceof DateTimeExpression<?> de)
                    yield de.min();
                yield Expressions.constant(null);
            }
            case "MAX" -> {
                if (fieldExpr instanceof NumberExpression<?> ne)
                    yield ne.max();
                if (fieldExpr instanceof ComparableExpressionBase<?> ce)
                    yield ce.max();
                if (fieldExpr instanceof StringExpression se)
                    yield se.max();
                if (fieldExpr instanceof DateTimeExpression<?> de)
                    yield de.max();
                yield Expressions.constant(null);
            }
            default -> throw new IllegalArgumentException("Unsupported aggregate function: " + fn);
        };
    }

    /* ============== Search / Filters ============== */
    private BooleanExpression buildSearchPredicate(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            String keyword,
            List<String> fields) {
        if (keyword == null || keyword.isBlank() || fields == null || fields.isEmpty())
            return Expressions.TRUE.eq(Expressions.TRUE);

        String like = "%" + keyword.toLowerCase() + "%";
        BooleanExpression acc = null;

        for (String f : fields) {
            Expression<?> exp = resolveExpression(d, joins, f);
            BooleanExpression e = null;
            if (exp instanceof StringExpression se) {
                e = se.lower().like(like);
            } else if (exp instanceof NumberExpression<?> ne) {
                e = buildNumericSearchPredicate(ne, keyword, f);
            }
            if (e != null)
                acc = (acc == null) ? e : acc.or(e);
        }
        return acc == null ? Expressions.TRUE.eq(Expressions.TRUE) : acc;
    }

    @SuppressWarnings("unchecked")
    private BooleanExpression buildNumericSearchPredicate(NumberExpression<?> ne, String keyword, String fieldName) {
        Class<?> type = FIELD_TYPES.getOrDefault(fieldName, String.class);
        try {
            if (type == Integer.class)
                return ((NumberExpression<Integer>) ne).eq(Integer.parseInt(keyword));
            if (type == Long.class)
                return ((NumberExpression<Long>) ne).eq(Long.parseLong(keyword));
            if (type == Double.class)
                return ((NumberExpression<Double>) ne).eq(Double.parseDouble(keyword));
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    private BooleanExpression buildFilterPredicate(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            FilterNode node) {
        if (node == null)
            return Expressions.TRUE.eq(Expressions.TRUE);

        List<BooleanExpression> parts = new ArrayList<>();

        if (node.getConditions() != null) {
            for (FilterNode.Condition c : node.getConditions()) {
                BooleanExpression be = conditionToExpression(d, joins, c);
                if (be != null)
                    parts.add(be);
            }
        }
        if (node.getGroups() != null) {
            for (FilterNode child : node.getGroups()) {
                BooleanExpression be = buildFilterPredicate(d, joins, child);
                if (be != null)
                    parts.add(be);
            }
        }

        if (parts.isEmpty())
            return Expressions.TRUE.eq(Expressions.TRUE);

        BooleanExpression acc = parts.get(0);
        for (int i = 1; i < parts.size(); i++) {
            acc = "OR".equalsIgnoreCase(node.getLogic()) ? acc.or(parts.get(i)) : acc.and(parts.get(i));
        }
        return acc;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private BooleanExpression conditionToExpression(PathBuilder<Docket> d,
            Map<String, Path<?>> joins,
            FilterNode.Condition c) {
        if (c.getField() == null || c.getOp() == null)
            return null;

        Expression<?> exp = resolveExpression(d, joins, c.getField());
        String op = c.getOp().toUpperCase();

        if ("IS_NULL".equals(op))
            return ((SimpleExpression<?>) exp).isNull();
        if ("NOT_NULL".equals(op))
            return ((SimpleExpression<?>) exp).isNotNull();

        Class<?> type = FIELD_TYPES.getOrDefault(c.getField(), String.class);
        Object v = c.getValue();

        if ("BETWEEN".equals(op)) {
            List<?> arr = asList(v);
            if (arr.size() < 2)
                return null;
            Object v1 = cast(arr.get(0), type);
            Object v2 = cast(arr.get(1), type);

            if (LocalDateTime.class.equals(type) && exp instanceof DateTimeExpression de) {
                return de.between((LocalDateTime) v1, (LocalDateTime) v2);
            } else if (exp instanceof NumberExpression ne) {
                return buildNumberBetween(ne, v1, v2, type);
            } else if (exp instanceof StringExpression se) {
                return se.goe(String.valueOf(v1)).and(se.loe(String.valueOf(v2)));
            }
            return null;
        }

        if ("IN".equals(op)) {
            List<?> arr = asList(v).stream().map(o -> cast(o, type)).toList();
            return ((SimpleExpression) exp).in(arr);
        }

        Object cv = cast(v, type);

        return switch (op) {
            case "EQ" -> ((SimpleExpression) exp).eq(cv);
            case "NE" -> ((SimpleExpression) exp).ne(cv);
            case "LIKE" -> (exp instanceof StringExpression se) ? se.likeIgnoreCase("%" + cv + "%") : null;
            case "GT" -> gt(exp, cv);
            case "GTE" -> gte(exp, cv);
            case "LT" -> lt(exp, cv);
            case "LTE" -> lte(exp, cv);
            default -> null;
        };
    }

    /*
     * ============================================================
     * Utility
     * ============================================================
     */
    private static List<?> asList(Object v) {
        if (v == null)
            return List.of();
        if (v instanceof List<?> l)
            return l;
        if (v.getClass().isArray())
            return Arrays.asList((Object[]) v);
        return List.of(v);
    }

    private static Object cast(Object v, Class<?> type) {
        if (v == null)
            return null;
        if (type.isInstance(v))
            return v;
        String s = String.valueOf(v);
        try {
            if (type == String.class)
                return s;
            if (type == Integer.class)
                return Integer.valueOf(s);
            if (type == Long.class)
                return Long.valueOf(s);
            if (type == Double.class)
                return Double.valueOf(s);
            if (type == LocalDateTime.class)
                return LocalDateTime.parse(s);
        } catch (Exception e) {
            return s;
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    private BooleanExpression buildNumberBetween(NumberExpression ne, Object v1, Object v2, Class<?> type) {
        if (type == Integer.class) {
            return ((NumberExpression<Integer>) ne).goe((Integer) v1)
                    .and(((NumberExpression<Integer>) ne).loe((Integer) v2));
        } else if (type == Long.class) {
            return ((NumberExpression<Long>) ne).goe((Long) v1).and(((NumberExpression<Long>) ne).loe((Long) v2));
        } else if (type == Double.class) {
            return ((NumberExpression<Double>) ne).goe((Double) v1)
                    .and(((NumberExpression<Double>) ne).loe((Double) v2));
        } else if (v1 instanceof Number && v2 instanceof Number) {
            NumberExpression<Double> de = (NumberExpression<Double>) ne;
            return de.goe(((Number) v1).doubleValue()).and(de.loe(((Number) v2).doubleValue()));
        }
        return null;
    }

    // ==== المقارنات مصحّحة باستعمال ComparableExpression بدل
    // ComparableExpressionBase ====

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private BooleanExpression gt(Expression<?> e, Object v) {
        if (e instanceof NumberExpression<?> ne) {
            if (v instanceof Integer i)
                return ((NumberExpression<Integer>) ne).gt(i);
            if (v instanceof Long l)
                return ((NumberExpression<Long>) ne).gt(l);
            if (v instanceof Double d)
                return ((NumberExpression<Double>) ne).gt(d);
            if (v instanceof Number n)
                return ((NumberExpression<Double>) ne).gt(n.doubleValue());
        }
        if (e instanceof DateTimeExpression<?> de)
            return ((DateTimeExpression) de).after((Comparable) v);
        if (e instanceof StringExpression se)
            return se.gt(String.valueOf(v));

        // Fallback بدون ComparableExpression<?> باش نتفاداو capture errors
        return Expressions.booleanTemplate("{0} > {1}", e, Expressions.constant(v));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private BooleanExpression gte(Expression<?> e, Object v) {
        if (e instanceof NumberExpression<?> ne) {
            if (v instanceof Integer i)
                return ((NumberExpression<Integer>) ne).goe(i);
            if (v instanceof Long l)
                return ((NumberExpression<Long>) ne).goe(l);
            if (v instanceof Double d)
                return ((NumberExpression<Double>) ne).goe(d);
            if (v instanceof Number n)
                return ((NumberExpression<Double>) ne).goe(n.doubleValue());
        }
        if (e instanceof DateTimeExpression<?> de)
            return ((DateTimeExpression) de).goe((Comparable) v);
        if (e instanceof StringExpression se)
            return se.goe(String.valueOf(v));

        return Expressions.booleanTemplate("{0} >= {1}", e, Expressions.constant(v));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private BooleanExpression lt(Expression<?> e, Object v) {
        if (e instanceof NumberExpression<?> ne) {
            if (v instanceof Integer i)
                return ((NumberExpression<Integer>) ne).lt(i);
            if (v instanceof Long l)
                return ((NumberExpression<Long>) ne).lt(l);
            if (v instanceof Double d)
                return ((NumberExpression<Double>) ne).lt(d);
            if (v instanceof Number n)
                return ((NumberExpression<Double>) ne).lt(n.doubleValue());
        }
        if (e instanceof DateTimeExpression<?> de)
            return ((DateTimeExpression) de).before((Comparable) v);
        if (e instanceof StringExpression se)
            return se.lt(String.valueOf(v));

        return Expressions.booleanTemplate("{0} < {1}", e, Expressions.constant(v));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private BooleanExpression lte(Expression<?> e, Object v) {
        if (e instanceof NumberExpression<?> ne) {
            if (v instanceof Integer i)
                return ((NumberExpression<Integer>) ne).loe(i);
            if (v instanceof Long l)
                return ((NumberExpression<Long>) ne).loe(l);
            if (v instanceof Double d)
                return ((NumberExpression<Double>) ne).loe(d);
            if (v instanceof Number n)
                return ((NumberExpression<Double>) ne).loe(n.doubleValue());
        }
        if (e instanceof DateTimeExpression<?> de)
            return ((DateTimeExpression) de).loe((Comparable) v);
        if (e instanceof StringExpression se)
            return se.loe(String.valueOf(v));

        return Expressions.booleanTemplate("{0} <= {1}", e, Expressions.constant(v));
    }

    /* ============== Path resolver + Joins registration ============== */
    private Expression<?> resolveExpression(PathBuilder<Docket> d, Map<String, Path<?>> joins, String field) {
        if (field == null || field.isBlank())
            return Expressions.constant(null);

        if (!field.contains("."))
            return simpleExpression(d, field);

        String[] parts = field.split("\\.");
        String prefix = parts[0]; // documents | statusHistory | historiques
        String leaf = parts[1];

        PathBuilder<?> alias = (PathBuilder<?>) joins.computeIfAbsent(prefix, p -> switch (p) {
            case "statusHistory" -> new PathBuilder<>(Status.class, "st");
            case "documents" -> new PathBuilder<>(Document.class, "doc");
            case "historiques" -> new PathBuilder<>(Historique.class, "his");
            default -> null;
        });

        if (alias == null)
            return simpleExpression(d, field);
        return simpleExpression(alias, leaf);
    }

    private Expression<?> simpleExpression(PathBuilder<?> pb, String field) {
        if (pb == null)
            return Expressions.constant(null);

        Class<?> t = FIELD_TYPES.getOrDefault(field, String.class);
        try {
            if (t == String.class)
                return pb.getString(field);
            if (t == Integer.class)
                return pb.getNumber(field, Integer.class);
            if (t == Long.class)
                return pb.getNumber(field, Long.class);
            if (t == Double.class)
                return pb.getNumber(field, Double.class);
            if (t == LocalDateTime.class)
                return pb.getDateTime(field, LocalDateTime.class);
        } catch (Exception e) {
            return pb.getString(field); // fallback
        }
        return pb.getString(field);
    }
}
