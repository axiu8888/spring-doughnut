package com.benefitj.spring.influxdb.template;

import com.alibaba.fastjson2.JSONObject;
import com.benefitj.core.CatchUtils;
import com.benefitj.core.DateFmtter;
import com.benefitj.core.ShutdownHook;
import com.benefitj.spring.influxdb.*;
import com.benefitj.spring.influxdb.convert.PointConverter;
import com.benefitj.spring.influxdb.convert.PointConverterFactory;
import com.benefitj.spring.influxdb.dto.*;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.disposables.Disposable;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import org.apache.commons.lang3.StringUtils;
import retrofit2.Response;

import java.io.*;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * InfluxDB 模板
 */
public interface InfluxTemplate {

  MediaType MEDIA_TYPE_STRING = MediaType.parse("text/plain");

  InfluxApi getApi();

  InfluxOptions getOptions();

  /**
   * Point转换器工厂
   *
   * @return {@link PointConverterFactory}
   */
  PointConverterFactory getConverterFactory();

  /**
   * Point转换器 {@link PointConverter}
   */
  default <T> PointConverter<T> getPointConverter(Class<T> type) {
    return getConverterFactory().getConverter(type);
  }

  /**
   * 转换成bean对象
   *
   * @param result 查询的结果集
   * @param type   bean类型
   * @return 返回解析的对象
   */
  default <T> List<T> mapperTo(QueryResult result, Class<T> type) {
    return getConverterFactory().mapperTo(result, type);
  }

  /**
   * 转换成行协议数据
   *
   * @param records 记录
   * @return 返回行协议数据
   */
  default <T> String lineProtocol(Collection<T> records) {
    List<String> lines = InfluxUtils.toLineProtocol(records);
    return String.join("\n", lines);
  }

  /**
   * 数据库名
   */
  default String getDatabase() {
    return getOptions().getDatabase();
  }

  /**
   * 缓存策略
   */
  default String getRetentionPolicy() {
    return getOptions().getRetentionPolicy();
  }

  /**
   * 批量写入时的一致性类型
   */
  default InfluxApi.ConsistencyLevel getConsistencyLevel() {
    return getOptions().getConsistencyLevel();
  }

  default RequestBody wrapBody(String lineProtocol) {
    return RequestBody.create(MEDIA_TYPE_STRING, lineProtocol);
  }

  /**
   * 写入
   *
   * @param record 记录
   * @param <T>    数据类型
   */
  default <T> void write(final T record) {
    if (record instanceof String) {
      write(wrapBody((String) record));
    } else if (record instanceof File) {
      write((File) record);
    } else if (record instanceof Point) {
      write(wrapBody(((Point) record).lineProtocol()));
    } else {
      write(wrapBody(String.join("\n", lineProtocol(Collections.singleton(record)))));
    }
  }

  /**
   * 写入
   *
   * @param records 记录
   * @param <T>     数据类型
   */
  default <T> void write(final T[] records) {
    write(Arrays.asList(records));
  }

  /**
   * 写入
   *
   * @param records 记录
   * @param <T>     数据类型
   */
  default <T> void write(final List<T> records) {
    write(wrapBody(String.join("\n", lineProtocol(records))));
  }

  /**
   * 写入文件
   *
   * @param database        数据库
   * @param retentionPolicy 缓存策略
   * @param batchPoints     批量写入的文件
   */
  default void write(String database, String retentionPolicy, String... batchPoints) {
    write(database, retentionPolicy, getConsistencyLevel(), wrapBody(String.join("\n", batchPoints)));
  }

  /**
   * 写入
   *
   * @param batchPoints 行协议数据
   */
  default void write(RequestBody batchPoints) {
    write(getDatabase(), getRetentionPolicy(), getConsistencyLevel(), batchPoints);
  }

  /**
   * 写入文件
   *
   * @param batchPoints 行协议数据的文件
   */
  default void write(File batchPoints) {
    write(getDatabase(), getRetentionPolicy(), getConsistencyLevel(), batchPoints);
  }

  /**
   * 写入文件
   *
   * @param database        数据库
   * @param retentionPolicy 缓存策略
   * @param batchPoints     批量写入的文件
   */
  default void write(String database, String retentionPolicy, File batchPoints) {
    write(database, retentionPolicy, getConsistencyLevel(), batchPoints);
  }

  /**
   * 写入
   *
   * @param db              数据库
   * @param retentionPolicy 保留策略
   * @param consistency     一致性类型
   * @param batchPoints     批量写入的文件
   */
  default void write(String db, String retentionPolicy, InfluxApi.ConsistencyLevel consistency, File batchPoints) {
    write(db, retentionPolicy, consistency, RequestBody.create(batchPoints, MEDIA_TYPE_STRING));
  }

  /**
   * 写入
   *
   * @param db              数据库
   * @param retentionPolicy 保留策略
   * @param consistency     一致性类型
   * @param batchPoints     批量写入的请求
   */
  default void write(String db,
                     String retentionPolicy,
                     InfluxApi.ConsistencyLevel consistency,
                     RequestBody batchPoints) {
    write(db, retentionPolicy, TimeUnit.NANOSECONDS, consistency, batchPoints);
  }

  /**
   * 写入
   *
   * @param db              数据库
   * @param retentionPolicy 保留策略
   * @param precision       时间精度
   * @param consistency     一致性类型
   * @param batchPoints     批量写入的请求
   */
  default void write(String db,
                     String retentionPolicy,
                     TimeUnit precision,
                     InfluxApi.ConsistencyLevel consistency,
                     RequestBody batchPoints) {
    AtomicReference<Throwable> error = new AtomicReference<>();
    write(db, retentionPolicy, precision, consistency, batchPoints, response -> {
      if (!response.isSuccessful()) {
        try {
          error.set(new InfluxException(response.errorBody().string()));
        } catch (IOException e) {
          error.set(CatchUtils.findRoot(e));
        }
      }
    }, error::set);
    if (error.get() != null) {
      throw new IllegalStateException(CatchUtils.findRoot(error.get()));
    }
  }

  /**
   * 写入
   *
   * @param db              数据库
   * @param retentionPolicy 保留策略
   * @param precision       时间精度
   * @param consistency     一致性类型
   * @param batchPoints     批量写入的请求
   * @param next            结果处理
   * @param error           错误处理
   */
  default void write(String db,
                     String retentionPolicy,
                     TimeUnit precision,
                     InfluxApi.ConsistencyLevel consistency,
                     RequestBody batchPoints,
                     Consumer<Response<ResponseBody>> next,
                     Consumer<Throwable> error) {
    precision = precision != null ? precision : TimeUnit.NANOSECONDS;
    consistency = consistency != null ? consistency : InfluxApi.ConsistencyLevel.ALL;
    InfluxDBLogger.get().debug("write, db: {}, retentionPolicy: {}, precision: {}, consistency: {}, batchPoints: {}"
        , db, retentionPolicy, precision, consistency, CatchUtils.ignore(batchPoints::contentLength, -1));
    getApi()
        .writePoints(db, retentionPolicy, InfluxTimeUtil.toTimePrecision(precision), consistency.value(), batchPoints)
        .subscribe(new SimpleSubscriber<Response<ResponseBody>>() {
          @Override
          public void onNext(Response<ResponseBody> response) {
            next.accept(response);
          }

          @Override
          public void onError(Throwable t) {
            error.accept(t);
          }
        });
  }

  /**
   * 查询结果 time 的默认 epoch（来自 {@link InfluxOptions#getQueryEpoch()}，默认 {@code ns}）。
   * 返回 null/空表示不传 epoch（RFC3339）。
   */
  default String getQueryEpoch() {
    InfluxOptions options = getOptions();
    if (options == null) {
      return InfluxApi.EPOCH_NS;
    }
    String epoch = options.getQueryEpoch();
    return StringUtils.isBlank(epoch) ? null : epoch;
  }

  /**
   * 查询（默认 epoch=ns）
   */
  default Flowable<QueryResult> query(final String query) {
    return query(getDatabase(), query);
  }

  /**
   * 查询（默认 epoch）
   */
  default Flowable<QueryResult> query(String db, final String query) {
    String epoch = getQueryEpoch();
    if (epoch == null) {
      return getApi().query(db, query);
    }
    return getApi().query(db, epoch, query);
  }

  /**
   * 查询（默认 epoch）
   */
  default Flowable<QueryResult> query(String query, int chunkSize) {
    return query(getDatabase(), query, chunkSize);
  }

  /**
   * 查询（默认 epoch）
   */
  default Flowable<QueryResult> query(String db, String query, int chunkSize) {
    return query(db, query, chunkSize, null);
  }

  /**
   * 查询（默认 epoch）
   */
  default Flowable<QueryResult> query(String db, String query, int chunkSize, String params) {
    return query(db, query, chunkSize, params, getQueryEpoch());
  }

  /**
   * 查询（显式 epoch；传 null 则 RFC3339）
   */
  Flowable<QueryResult> query(String db, String query, int chunkSize, String params, String epoch);

  /**
   * 管理类查询（无 db / 无 epoch），如 SHOW DATABASES。
   */
  QueryResult postQuery(String query);

  /**
   * 查询（默认 epoch）
   */
  default QueryResult postQuery(String db, String query) {
    return postQuery(db, query, getQueryEpoch());
  }

  /**
   * 查询（显式 epoch；传 null 则 RFC3339）
   */
  QueryResult postQuery(String db, String query, String epoch);

  /**
   * Ping the database.
   *
   * @return the response of the ping execution
   */
  default Pong ping() {
    AtomicReference<Pong> ref = new AtomicReference<>();
    long started = System.currentTimeMillis();
    getApi()
        .ping()
        .subscribe(SimpleSubscriber.create(response -> {
          Headers headers = response.headers();
          String version = "unknown";
          for (String name : headers.toMultimap().keySet()) {
            if (null != name && "X-Influxdb-Version".equalsIgnoreCase(name)) {
              version = headers.get(name);
              break;
            }
          }
          Pong pong = new Pong();
          pong.setVersion(version);
          pong.setResponseTime(System.currentTimeMillis() - started);
          ref.set(pong);
        }));
    return ref.get();
  }

  /**
   * Return the version of the connected database.
   *
   * @return the version String, otherwise unknown
   */
  default String version() {
    Pong pong = ping();
    return pong != null ? pong.getVersion() : "unknown";
  }

  /**
   * 统计
   *
   * @param measurement 表
   * @param column      列
   * @param startTime   开始时间
   * @param endTime     结束时间
   * @return 返回统计信息
   */
  default CountInfo queryCountInfo(String measurement, String column, long startTime, long endTime) {
    return queryCountInfo(measurement, column, startTime, endTime, null);
  }

  /**
   * 统计
   *
   * @param measurement 表
   * @param column      列
   * @param startTime   开始时间
   * @param endTime     结束时间
   * @return 返回统计信息
   */
  default CountInfo queryCountInfo(String measurement, String column, long startTime, long endTime, String condition) {
    return queryCountInfo(getDatabase(), measurement, column, startTime, endTime, condition);
  }

  /**
   * 统计
   *
   * @param db          数据库
   * @param measurement 表
   * @param column      列
   * @param startTime   开始时间
   * @param endTime     结束时间
   * @return 返回统计信息
   */
  default CountInfo queryCountInfo(String db, String measurement, String column, long startTime, long endTime, String condition) {
    String utcPattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";
    String clause = String.format("FROM \"%s\" WHERE time >= '%s' AND time <= '%s' %s"
        , measurement, DateFmtter.fmtUtc(startTime, utcPattern), DateFmtter.fmtUtc(endTime, utcPattern), (condition != null ? condition.trim() : ""));
    // count
    String sql = String.format("SELECT count(%s) AS count %s", column, clause)
        // first
        + String.format(";\nSELECT first(%s) AS first %s ORDER BY time ASC LIMIT 1", column, clause)
        // last
        + String.format(";\nSELECT last(%s) AS last %s ORDER BY time DESC LIMIT 1", column, clause);
    final CountInfo info = new CountInfo();
    info.setSql(sql);
    query(db, sql, 100).subscribe(qr -> {
      if (qr.hasError()) {
        info.setError(qr.getError());
        return;
      }

      final DefaultValueConverter c = new DefaultValueConverter();
      qr.getResults()
          .stream()
          .filter(r -> !r.hasError())
          .filter(r -> r.getSeries() != null && !r.getSeries().isEmpty())
          .flatMap(r -> r.getSeries().stream())
          .forEach(series -> {
            c.setSeries(series);
            c.setPosition(0);
            if (column.equalsIgnoreCase("*")) {
              for (String columnName : c.getColumns()) {
                if (columnName.equalsIgnoreCase("time")) {
                  continue;
                }
                info.getDetails().put(columnName, c.getValue(columnName, null));
                if (columnName.startsWith("count")) {
                  info.setCount(Math.max(c.getLong(columnName, 0L), info.getCount()));
                } else if (columnName.startsWith("first")) {
                  if (c.getValue(columnName, null) != null)
                    info.setStartTime(c.getTime());
                } else if (columnName.startsWith("last")) {
                  if (c.getValue(columnName, null) != null)
                    info.setEndTime(c.getTime());
                }
              }
            } else {
              info.setCount(Math.max(c.getLong("count", 0L), info.getCount()));
              if (c.getValue("first", null) != null) info.setStartTime(c.getTime());
              if (c.getValue("last", null) != null) info.setEndTime(c.getTime());
            }
          });
    });
    return info;
  }

  /**
   * create new database
   *
   * @param database database name
   * @return result
   */
  default QueryResult createDatabase(String database) {
    return postQuery("CREATE DATABASE \"" + database + "\"");
  }

  /**
   * 获取数据库（默认全部）
   */
  default List<String> showDatabases() {
    return showDatabases(false);
  }

  /**
   * 获取数据库
   *
   * @param owner 是否仅获取自己的
   * @return 返回数据库
   */
  default List<String> showDatabases(boolean owner) {
    return getObjectsStream(postQuery("SHOW DATABASES"))
        .flatMap(Collection::stream)
        .map(String::valueOf)
        .filter(db -> !db.startsWith("_internal"))
        .filter(db -> !owner || db.startsWith(getDatabase()))
        .collect(Collectors.toList());
  }

  /**
   * 获取全部的持续查询
   */
  default List<ContinuousQuery> getContinuousQueries() {
    return getContinuousQueries(null);
  }

  /**
   * 获取全部的持续查询
   */
  default List<ContinuousQuery> getContinuousQueries(String database) {
    String query = "SHOW CONTINUOUS QUERIES";
    return getResults(query)
        .stream()
        .filter(r -> r != null && r.getSeries() != null)
        .flatMap(r -> r.getSeries().stream())
        .filter(s -> InfluxUtils.isNotBlank(database) || s.getName().equals(database))
        .filter(s -> s.getValues() != null)
        .flatMap(s -> s.getValues()
            .stream()
            .map(values -> {
              ContinuousQuery cq = new ContinuousQuery();
              cq.setDatabase(s.getName());
              cq.setName(String.valueOf(values.get(0)));
              cq.setQuery(String.valueOf(values.get(1)));
              return cq;
            }))
        .collect(Collectors.toList());
  }

  /**
   * obtain all retention policies
   *
   * @return return retention policies
   */
  default List<InfluxRetentionPolicy> getRetentionPolicies() {
    return getRetentionPolicies(getDatabase());
  }

  /**
   * obtain all retention policies
   *
   * @param db database name
   * @return return retention policies
   */
  default List<InfluxRetentionPolicy> getRetentionPolicies(String db) {
    QueryResult queryResult = postQuery(db, "SHOW RETENTION POLICIES ON " + db);
    return getConverterFactory().mapperTo(queryResult, InfluxRetentionPolicy.class);
  }

  /**
   * 创建保留策略
   */
  default QueryResult createRetentionPolicy(final String rpName,
                                            final String database,
                                            final String duration,
                                            final String shardDuration,
                                            final int replicationFactor,
                                            final boolean isDefault) {
    Preconditions.checkNonEmptyString(rpName, "retentionPolicyName");
    Preconditions.checkNonEmptyString(database, "database");
    Preconditions.checkNonEmptyString(duration, "retentionDuration");
    Preconditions.checkDuration(duration, "retentionDuration");
    if (StringUtils.isNotBlank(shardDuration)) {
      Preconditions.checkDuration(shardDuration, "shardDuration");
    }
    Preconditions.checkPositiveNumber(replicationFactor, "replicationFactor");

    StringBuilder queryBuilder = new StringBuilder("CREATE RETENTION POLICY \"");
    queryBuilder.append(rpName)
        .append("\" ON \"")
        .append(database)
        .append("\" DURATION ")
        .append(duration)
        .append(" REPLICATION ")
        .append(replicationFactor);
    if (shardDuration != null && !shardDuration.isEmpty()) {
      queryBuilder.append(" SHARD DURATION ");
      queryBuilder.append(shardDuration);
    }
    if (isDefault) {
      queryBuilder.append(" DEFAULT");
    }
    return postQuery(queryBuilder.toString());
  }

  /**
   * 创建保留策略
   */
  default QueryResult createRetentionPolicy(final String rpName,
                                            final String database,
                                            final String duration,
                                            final int replicationFactor,
                                            final boolean isDefault) {
    return createRetentionPolicy(rpName, database, duration, null, replicationFactor, isDefault);
  }

  /**
   * 创建保留策略
   */
  default QueryResult createRetentionPolicy(final String rpName,
                                            final String database,
                                            final String duration,
                                            final String shardDuration,
                                            final int replicationFactor) {
    return createRetentionPolicy(rpName, database, duration, shardDuration, replicationFactor, false);
  }

  /**
   * 创建订阅者(用于备份数据)
   *
   * @param name      名称
   * @param isAny     是否为 ANY，如果为ANY，有多个UDP订阅时会轮询分发
   * @param addresses 远程地址
   * @return 创建结果
   */
  default QueryResult createSubscription(String name, boolean isAny, String... addresses) {
    return createSubscription(name, getDatabase(), getRetentionPolicy(), isAny, addresses);
  }

  /**
   * 创建订阅者(用于备份数据)
   *
   * @param name            名称
   * @param db              数据库
   * @param retentionPolicy 保留策略
   * @param isAny           是否为 ANY，如果为ANY，有多个UDP订阅时会轮询分发
   * @param addresses       远程地址
   * @return 创建结果
   */
  default QueryResult createSubscription(String name, String db, String retentionPolicy, boolean isAny, String... addresses) {
    // CREATE SUBSCRIPTION "sub0" ON "mydb"."autogen" DESTINATIONS ALL 'http://www.example.com:8086', 'http://www.example2.com:8086'
    // CREATE SUBSCRIPTION "sub0" ON "mydb"."autogen" DESTINATIONS ANY 'udp://www.example.com:9090', 'udp://www.example2.com:9090'
    String query = String.format("CREATE SUBSCRIPTION \"%s\" ON \"%s\".\"%s\" DESTINATIONS %s '%s'"
        , name, db, retentionPolicy, isAny ? "ANY" : "ALL", String.join("', '", addresses));
    QueryResult result = postQuery(query);
    if (result.hasError()) {
      throw new IllegalStateException(result.getError());
    }
    return result;
  }

  /**
   * 展示当前正在订阅的配置
   */
  default List<Subscription> showSubscriptions() {
    List<Subscription> subscriptions = new ArrayList<>();
    QueryResult queryResult = postQuery("SHOW SUBSCRIPTIONS");
    Flowable.just(queryResult)
        .subscribe(new QueryObserver() {
          @Override
          public void onSeriesNext(List<Object> values, ValueConverter c, int position) {
            JSONObject json = new JSONObject();
            json.put("db", c.getName());
            c.getColumns().forEach(column -> json.put(column, c.getValue(column, null)));
            subscriptions.add(json.toJavaObject(Subscription.class));
          }
        });
    return subscriptions;
  }

  /**
   * 创建订阅者(用于备份数据)
   *
   * @param name 名称
   * @return 创建结果
   */
  default QueryResult dropSubscription(String name) {
    return dropSubscription(name, getDatabase(), getRetentionPolicy());
  }

  /**
   * 创建订阅者(用于备份数据)
   *
   * @param name            名称
   * @param db              数据库
   * @param retentionPolicy 保留策略
   * @return 创建结果
   */
  default QueryResult dropSubscription(String name, String db, String retentionPolicy) {
    // DROP SUBSCRIPTION "<subscription_name>" ON "<db_name>"."<retention_policy>"
    return postQuery(String.format("DROP SUBSCRIPTION \"%s\" ON \"%s\".\"%s\"", name, db, retentionPolicy));
  }

  /**
   * 创建 continuous query
   *
   * @param name          名称
   * @param database      数据库
   * @param selectIntoSQL select into 语句: select a,b,c from test where time >= now() - 1d into test2
   * @return 返回结果
   */
  default QueryResult createContinuousQuery(String name, String database, String selectIntoSQL) {
    String sql = "CREATE CONTINUOUS QUERY \"" + name + "\""
        + "\nON \"" + database + "\""
        + "\nBEGIN"
        + "\n" + (selectIntoSQL)
        + "\nEND";
    String newSql = String.join(" ", sql.split("\n")).replace("\t", " ").replace("  ", " ");
    return postQuery(database, newSql);
  }

  /**
   * 获取 MEASUREMENT 的 TAG keys
   *
   * @param measurement MEASUREMENT
   * @return return TAG list
   */
  default List<String> getTagKeys(String measurement) {
    return getTagKeys(getDatabase(), measurement);
  }

  /**
   * 获取 MEASUREMENT 的 TAG keys
   *
   * @param db          database name
   * @param measurement MEASUREMENT
   * @return return TAG list
   */
  default List<String> getTagKeys(String db, String measurement) {
    QueryResult showTagKeyResult = postQuery(db, "SHOW TAG KEYS FROM " + measurement);
    return getObjectsStream(showTagKeyResult)
        .flatMap(Collection::stream)
        .flatMap(o -> Stream.of(String.valueOf(o)))
        .collect(Collectors.toList());
  }

  /**
   * 获取 TAG values
   *
   * @param measurement measurements
   * @param tagKey      tag key
   * @return return TAG key value list
   */
  default List<String> getTagValues(String measurement, String tagKey) {
    return getTagValues(getDatabase(), measurement, tagKey);
  }

  /**
   * 获取 TAG values
   *
   * @param db          database name
   * @param measurement measurements
   * @param tagKey      tag key
   * @return return TAG key value list
   */
  default List<String> getTagValues(String db, String measurement, String tagKey) {
    final String sql = "SHOW TAG VALUES FROM \"" + measurement + "\" WITH KEY = \"" + tagKey + "\"";
    QueryResult queryResult = postQuery(db, sql);
    return getObjectsStream(queryResult)
        .flatMap(values -> Stream.of((String) values.get(1)))
        .collect(Collectors.toList());
  }

  /**
   * 获取 TAG values MAP
   *
   * @param measurement measurement
   * @return return TAG values Map
   */
  default Map<String, List<String>> getTagValuesMap(String measurement) {
    return getTagValuesMap(getDatabase(), measurement);
  }

  /**
   * 获取 TAG values MAP
   *
   * @param db          database name
   * @param measurement measurement
   * @return return TAG values Map
   */
  default Map<String, List<String>> getTagValuesMap(String db, String measurement) {
    final List<String> tagKeys = getTagKeys(db, measurement);
    final Map<String, List<String>> tagValuesMap = new LinkedHashMap<>();
    for (String tagKey : tagKeys) {
      List<String> values = getTagValues(db, measurement, tagKey);
      tagValuesMap.put(tagKey, values);
    }
    return tagValuesMap;
  }

  /**
   * 删除TAG
   *
   * @param db          数据库
   * @param measurement 表
   * @param tagName     TAG名
   */
  @Deprecated
  default void deleteTagValues(String db, String measurement, String tagName) {
    //postQuery(db, "DELETE ");
    throw new IllegalStateException("不支持此操作");
  }

  /**
   * obtain measurements
   *
   * @return return measurement list
   */
  default List<String> getMeasurements() {
    return getMeasurements(getDatabase());
  }

  /**
   * obtain measurements
   *
   * @param db database name
   * @return return measurement list
   */
  default List<String> getMeasurements(String db) {
    QueryResult showMeasurementResult = postQuery(db, "SHOW MEASUREMENTS ON " + db);
    return getObjectsStream(showMeasurementResult)
        .flatMap(Collection::stream)
        .flatMap(o -> Stream.of((String) o))
        .collect(Collectors.toList());
  }

  /**
   * 删除数据库
   *
   * @param measurement 表名
   * @return 返回结果
   */
  default QueryResult dropMeasurement(String measurement) {
    return dropMeasurement(getDatabase(), measurement);
  }

  /**
   * 删除数据库
   *
   * @param database    数据库名
   * @param measurement 表名
   * @return 返回结果
   */
  default QueryResult dropMeasurement(String database, String measurement) {
    return postQuery(database, "DROP MEASUREMENT " + measurement);
  }

  /**
   * 删除数据库
   *
   * @return 返回结果
   */
  default QueryResult dropDatabase() {
    return dropDatabase(getDatabase());
  }

  /**
   * 删除数据库
   *
   * @param database 数据库名
   * @return 返回结果
   */
  default QueryResult dropDatabase(String database) {
    return postQuery(database, "DROP DATABASE " + database);
  }

  /**
   * Obtain field key map
   *
   * @param retentionPolicy retention policy
   * @param measurement     measurement
   * @return return field key map
   */
  default Map<String, FieldKey> getFieldKeys(String retentionPolicy, String measurement) {
    return getFieldKeys(getDatabase(), retentionPolicy, measurement);
  }

  /**
   * Obtain field key map
   *
   * @param db              database name
   * @param retentionPolicy retention policy
   * @param measurement     measurement
   * @return return field key map
   */
  default Map<String, FieldKey> getFieldKeys(String db, String retentionPolicy, String measurement) {
    return getFieldKeys(db, retentionPolicy, measurement, true);
  }

  /**
   * Obtain field key map
   *
   * @param measurement measurement
   * @param containTags contains tag
   * @return return field key map
   */
  default Map<String, FieldKey> getFieldKeys(String measurement, boolean containTags) {
    return getFieldKeys(getDatabase(), getRetentionPolicy(), measurement, containTags);
  }

  /**
   * Obtain field key map
   *
   * @param db              database name
   * @param retentionPolicy retention policy
   * @param measurement     measurement
   * @param containTags     contains tag
   * @return return field key map
   */
  default Map<String, FieldKey> getFieldKeys(String db, String retentionPolicy, String measurement, boolean containTags) {
    final String sql = "SHOW FIELD KEYS FROM \"" + retentionPolicy + "\".\"" + measurement + "\"";
    QueryResult queryResult = postQuery(db, sql);
    List<FieldKey> fieldKeys = getObjectsStream(queryResult)
        .flatMap(values -> Stream.of(FieldKey.builder()
            .setColumn((String) values.get(0))
            .setFieldType(FieldKey.getFieldType((String) values.get(1)))
            .build()))
        .collect(Collectors.toList());
    if (fieldKeys.isEmpty()) return Collections.emptyMap();//空字段
    final Map<String, FieldKey> map = new ConcurrentHashMap<>();
    fieldKeys.add(FieldKey.tag("time"));//添加时间字段
    fieldKeys.forEach(kf -> map.put(kf.getAlias(), kf));
    if (containTags) {
      getTagKeys(db, measurement)
          .stream()
          .map(tag -> FieldKey.tag(tag, map.containsKey(tag) ? tag + "_1" : null))
          .forEach(fk -> {
            map.put(fk.getAlias(), fk);
            //如果tag和普通字段重复，将普通字段改为tag
            if (map.containsKey(fk.getColumn())) {
              map.get(fk.getColumn()).setTag(true);
            }
          });
    }
    return map;
  }


  default Stream<List<Object>> getObjectsStream(QueryResult queryResult) {
    return getResults(queryResult)
        .stream()
        .filter(r -> r.getSeries() != null)
        .flatMap(r -> r.getSeries().stream())
        .flatMap(s -> s.getValues().stream());
  }

  /**
   * 检查 QueryResult
   */
  default boolean checkResult(QueryResult result) {
    List<QueryResult.Result> results = result.getResults();
    return result.getError() == null && (results != null && !results.isEmpty());
  }

  /**
   * get QueryResult.Result list
   */
  default List<QueryResult.Result> getResults(QueryResult result) {
    if (checkResult(result)) {
      List<QueryResult.Result> results = result.getResults();
      if (results.size() == 1 && results.get(0).hasError()) {
        throw new IllegalStateException(results.get(0).getError());
      }
      return results;
    }
    throw new IllegalStateException(result.getError());
  }

  /**
   * get QueryResult.Result list
   */
  default List<QueryResult.Result> getResults(String query) {
    QueryResult queryResult = postQuery(query);
    return getResults(queryResult);
  }

  /**
   * get QueryResult.Result list
   */
  default List<QueryResult.Result> getResults(String db, String query) {
    QueryResult queryResult = postQuery(db, query);
    return getResults(queryResult);
  }

  /**
   * 创建持续保留策略
   * CREATE RETENTION POLICY "rp_2w" ON "test_db" DURATION 2w REPLICATION 1;
   *
   * @param db       数据库
   * @param rpName   保留策略名称
   * @param duration 保留时长
   * @return 返回创建结果，如果是null，表示已存在，不需要创建
   */
  default QueryResult createRPIfNotExist(String db, String rpName, String duration) {
    final Map<String, InfluxRetentionPolicy> map = new LinkedHashMap<>();
    getRetentionPolicies(db).forEach(rp -> map.put(rp.getName(), rp)); // 查询保留策略
    if (map.containsKey(rpName)) return null;
    // 创建保留策略
    return createRetentionPolicy(
        rpName,   // 保留策略名称
        db, // 数据库名称
        duration, // 数据持久化时间
        1, // 复制片，如果是集群，可以拷贝多份
        false // 是否为数据库默认的策略
    );
  }

  /**
   * 创建持续查询
   *
   * @param db 数据库
   * @param selectSql SQL ->
   *                  SELECT a, b, b
   *                  INTO 'rp'.'table'
   *                  GROUP BY time(1h), tag1, tag2
   * @param cqName 持续查询名称
   * @return 返回创建结果，如果是null，表示已存在，不需要创建
   */
  default boolean createCQIfNotExist(String db, String cqName, String selectSql) {
    final Map<String, ContinuousQuery> map = new LinkedHashMap<>();
    getContinuousQueries(db).forEach(cq -> map.put(cq.getName(), cq));
    if (map.containsKey(cqName)) return true;// 已经存在此名称的持续查询
    QueryResult qr = createContinuousQuery(cqName, db, selectSql);
    if (qr.hasError())
      throw new IllegalStateException(qr.getError());
    return true;
  }

  /**
   * 导出成文件
   *
   * @param out         输出的流
   * @param measurement 表名
   * @param chunkSize   块大小，即每次分批给多少条数据
   * @param startTime   开始时间
   * @param endTime     结束时间
   * @param condition   条件：AND deviceId = '123456' AND status = 1
   * @return 是否导出成功，如果不存在，导出则为false，否则为true，或抛出异常
   */
  default boolean export(File out, String measurement, int chunkSize, Long startTime, Long endTime, String condition) {
    try (final BufferedWriter writer = new BufferedWriter(new FileWriter(out));) {
      return export(writer, measurement, chunkSize, startTime, endTime, condition);
    } catch (IOException e) {
      throw new IllegalStateException(CatchUtils.findRoot(e));
    }
  }

  /**
   * 导出成文件
   *
   * @param out         输出的流
   * @param measurement 表名
   * @param chunkSize   块大小，即每次分批给多少条数据
   * @param startTime   开始时间
   * @param endTime     结束时间
   * @param condition   条件：AND deviceId = '123456' AND status = 1
   * @return 是否导出成功，如果不存在，导出则为false，否则为true，或抛出异常
   */
  default boolean export(Writer out, String measurement, int chunkSize, Long startTime, Long endTime, String condition) {
    return export(out, getDatabase(), getRetentionPolicy(), measurement, chunkSize, startTime, endTime, condition);
  }

  /**
   * 导出成文件
   *
   * @param out             输出的流
   * @param db              数据库
   * @param retentionPolicy 策略
   * @param measurement     表名
   * @param chunkSize       块大小，即每次分批给多少条数据
   * @param startTime       开始时间
   * @param endTime         结束时间
   * @param condition       条件：AND deviceId = '123456' AND status = 1
   * @return 是否导出成功，如果不存在，导出则为false，否则为true，或抛出异常
   */
  default boolean export(Writer out, String db, String retentionPolicy, String measurement, int chunkSize, Long startTime, Long endTime, String condition) {
    return export((queryResult, fieldKeyMap) -> InfluxUtils.writeLines(out, queryResult, fieldKeyMap), db, retentionPolicy, measurement, chunkSize, startTime, endTime, condition);
  }

  /**
   * 导出成文件
   *
   * @param consumer    处理
   * @param measurement 表名
   * @param chunkSize   块大小，即每次分批给多少条数据
   * @param startTime   开始时间
   * @param endTime     结束时间
   * @param condition   条件：AND deviceId = '123456' AND status = 1
   * @return 是否导出成功，如果不存在，导出则为false，否则为true，或抛出异常
   */
  default boolean export(BiConsumer<QueryResult, Map<String, FieldKey>> consumer, String measurement, int chunkSize, Long startTime, Long endTime, String condition) {
    return export(consumer, getDatabase(), getRetentionPolicy(), measurement, chunkSize, startTime, endTime, condition);
  }

  /**
   * 导出成文件
   *
   * @param consumer        处理
   * @param db              数据库
   * @param retentionPolicy 策略
   * @param measurement     表名
   * @param chunkSize       块大小，即每次分批给多少条数据
   * @param startTime       开始时间
   * @param endTime         结束时间
   * @param condition       条件：AND deviceId = '123456' AND status = 1
   * @return 是否导出成功，如果不存在，导出则为false，否则为true，或抛出异常
   */
  default boolean export(BiConsumer<QueryResult, Map<String, FieldKey>> consumer, String db, String retentionPolicy, String measurement, int chunkSize, Long startTime, Long endTime, String condition) {
    Map<String, FieldKey> fieldKeyMap = getFieldKeys(db, retentionPolicy, measurement, true);
    if (fieldKeyMap.isEmpty()) {
      return false;
    }
    String clause = (""
        + (startTime != null ? " AND time >= '" + DateFmtter.fmtUtcS(startTime) + "'" : "")
        + (endTime != null ? " AND time <= '" + DateFmtter.fmtUtcS(endTime) + "'" : "")
        + condition).trim();
    String sql = "SELECT * FROM \"" + measurement + "\" " + String.join(" ",
        clause.isEmpty() ? clause : (clause.startsWith("WHERE") || clause.startsWith("where") ? clause : "WHERE 1=1 " + clause)
    );
    AtomicReference<Throwable> error = new AtomicReference<>();
    Disposable disposable = query(db, sql, chunkSize)
        .subscribe(queryResult -> consumer.accept(queryResult, fieldKeyMap), error::set);
    ShutdownHook.register(disposable::dispose);
    if (error.get() != null) {
      throw new IllegalStateException(CatchUtils.findRoot(error.get()));
    }
    return true;
  }

  default String encodeQuery(String query) {
    try {
      return URLEncoder.encode(query, StandardCharsets.UTF_8);
    } catch (Exception e) {
      return query;
    }
  }

  default String decodeQuery(String query) {
    try {
      return URLDecoder.decode(query, StandardCharsets.UTF_8);
    } catch (Exception e) {
      return query;
    }
  }

}
