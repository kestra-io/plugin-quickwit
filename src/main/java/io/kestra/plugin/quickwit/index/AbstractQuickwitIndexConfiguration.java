package io.kestra.plugin.quickwit.index;

import java.util.LinkedHashMap;
import java.util.Map;

import io.kestra.core.exceptions.IllegalVariableEvaluationException;
import io.kestra.core.http.HttpRequest;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContext;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
public abstract class AbstractQuickwitIndexConfiguration extends AbstractQuickwitIndex {
    @Schema(
        title = "Doc mapping",
        description = """
            Doc mapping of the index: how documents are parsed and which fields are indexed and fast.
            See the [doc mapping documentation](https://quickwit.io/docs/configuration/index-config#doc-mapping).
            """
    )
    @NotNull
    @PluginProperty(group = "main")
    private Property<Map<String, Object>> docMapping;

    @Schema(
        title = "Index URI",
        description = """
            Storage URI holding the index files, for example `s3://my-bucket/logs`.
            For a new index, Quickwit defaults to `{default_index_root_uri}/{index}`.
            When updating an index with a custom storage URI, supply its current URI.
            """
    )
    @PluginProperty(group = "main")
    private Property<String> indexUri;

    @Schema(
        title = "Indexing settings",
        description = """
            Merge policy and commit settings of the index.
            See [indexing settings](https://quickwit.io/docs/configuration/index-config#indexing-settings).
            """
    )
    @PluginProperty(group = "advanced")
    private Property<Map<String, Object>> indexingSettings;

    @Schema(
        title = "Search settings",
        description = """
            Search settings of the index, for example `default_search_fields`.
            See [search settings](https://quickwit.io/docs/configuration/index-config#search-settings).
            """
    )
    @PluginProperty(group = "advanced")
    private Property<Map<String, Object>> searchSettings;

    @Schema(
        title = "Retention",
        description = """
            Retention policy of the index, for example `{period: "30 days", schedule: "@daily"}`.
            See [retention policy](https://quickwit.io/docs/configuration/index-config#retention-policy).
            """
    )
    @PluginProperty(group = "advanced")
    private Property<Map<String, Object>> retention;

    protected HttpRequest.JsonRequestBody indexConfiguration(RunContext runContext, String index, String version)
        throws IllegalVariableEvaluationException {
        Map<String, Object> docMapping = requiredMap(
            runContext,
            this.docMapping,
            "docMapping",
            "https://quickwit.io/docs/configuration/index-config#doc-mapping"
        );

        Map<String, Object> configuration = new LinkedHashMap<>();
        putIfPresent(configuration, "version", version);
        configuration.put("index_id", index);
        putIfPresent(configuration, "index_uri", runContext.render(this.indexUri).as(String.class).orElse(null));
        configuration.put("doc_mapping", docMapping);
        putIfPresent(configuration, "indexing_settings", runContext.render(this.indexingSettings).asMap(String.class, Object.class));
        putIfPresent(configuration, "search_settings", runContext.render(this.searchSettings).asMap(String.class, Object.class));
        putIfPresent(configuration, "retention", runContext.render(this.retention).asMap(String.class, Object.class));

        return HttpRequest.JsonRequestBody.of(configuration);
    }
}
