package io.kestra.plugin.quickwit.index;

import java.util.Map;

import io.kestra.core.http.HttpRequest;
import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.quickwit.models.IndexMetadata;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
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
@Schema(
    title = "Update a Quickwit index",
    description = """
        Replaces the configuration of an index in Quickwit 0.9 or later. Supply the full configuration:
        omitted settings reset to their defaults and omitting `retention` removes the retention policy.
        The storage URI of an existing index is immutable.

        Indexers pick up doc mapping and indexing settings on the next control-plane indexing plan.
        Search settings take effect on the next query, and retention takes effect on the janitor's
        next state refresh.

        Updating the doc mapping leaves existing data as indexed. Quickwit maps queries and results
        on older splits on a best-effort basis. With the ingest or Elasticsearch bulk API (V2), new
        documents routed to existing shards are still validated against the previous doc mapping.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Set the retention policy of an existing logs index",
            full = true,
            code = """
                id: quickwit_update_index
                namespace: company.team

                tasks:
                  - id: update
                    type: io.kestra.plugin.quickwit.index.Update
                    url: "http://localhost:7280"
                    index: app-logs
                    configVersion: "0.8"
                    docMapping:
                      timestamp_field: timestamp
                      field_mappings:
                        - name: timestamp
                          type: datetime
                          input_formats:
                            - unix_timestamp
                          fast: true
                        - name: message
                          type: text
                    searchSettings:
                      default_search_fields:
                        - message
                    retention:
                      period: "30 days"
                      schedule: "@daily"

                  - id: updated
                    type: io.kestra.plugin.core.log.Log
                    message: "Updated index {{ outputs.update.indexUid }}"
                """
        )
    }
)
public class Update extends AbstractQuickwitIndexConfiguration implements RunnableTask<Update.Output> {
    @Schema(
        title = "Configuration format version",
        description = "Quickwit index configuration format version, for example `0.8`. Sent as `version` in the request."
    )
    @NotNull
    @PluginProperty(group = "main")
    private Property<String> configVersion;

    @Schema(
        title = "Create the index if missing",
        description = "If true, create the index when it does not exist. By default, a missing index causes the update to fail."
    )
    @Builder.Default
    @PluginProperty(group = "advanced")
    private Property<Boolean> create = Property.ofValue(false);

    @Override
    public Update.Output run(RunContext runContext) throws Exception {
        String rIndex = required(runContext, getIndex(), "index");
        String version = required(runContext, this.configVersion, "configVersion");
        boolean createIfMissing = runContext.render(this.create).as(Boolean.class).orElse(false);
        Map<String, Boolean> query = createIfMissing ? Map.of("create", true) : Map.of();
        HttpRequest request = request(
            runContext,
            "PUT",
            "indexes/" + pathSegment(rIndex),
            query,
            indexConfiguration(runContext, rIndex, version)
        ).build();

        IndexMetadata metadata;
        try (var client = client(runContext)) {
            metadata = execute(client, request, IndexMetadata.class, "update of index '" + rIndex + "'");
        }

        return Output.builder()
            .index(rIndex)
            .indexUid(metadata.getIndexUid())
            .createTimestamp(metadata.getCreateTimestamp())
            .metadata(metadata)
            .build();
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(
            title = "Index ID",
            description = "ID of the updated index."
        )
        private String index;

        @Schema(
            title = "Index UID",
            description = "Server-generated unique identifier of the index."
        )
        private String indexUid;

        @Schema(
            title = "Creation timestamp",
            description = "Creation timestamp of the index, in seconds."
        )
        private Long createTimestamp;

        @Schema(
            title = "Index metadata",
            description = "Full metadata of the index, including its effective configuration and sources."
        )
        private IndexMetadata metadata;
    }
}
