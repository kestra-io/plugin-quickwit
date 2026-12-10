package io.kestra.plugin.quickwit.index;

import io.kestra.core.http.HttpRequest;
import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.quickwit.models.IndexMetadata;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/**
 * Creates a Quickwit index.
 *
 * @see <a href="https://quickwit.io/docs/configuration/index-config">Quickwit index configuration</a>
 */
@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
@Schema(
    title = "Create a Quickwit index",
    description = """
        Creates an index from a doc mapping, and optional indexing settings, search settings and retention
        policy.

        Quickwit also accepts the index configuration as a YAML document. This task sends JSON, which cannot
        carry YAML comments or anchors.
        """
)
@Plugin(
    examples = {
        @Example(
            title = "Create a logs index with a one week retention",
            full = true,
            code = """
                id: quickwit_create_index
                namespace: company.team

                tasks:
                  - id: create
                    type: io.kestra.plugin.quickwit.index.Create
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
                        - name: service
                          type: text
                          fast: true
                        - name: severity
                          type: text
                          fast: true
                        - name: message
                          type: text
                    searchSettings:
                      default_search_fields:
                        - message
                    retention:
                      period: "7 days"
                      schedule: "@daily"

                  - id: created
                    type: io.kestra.plugin.core.log.Log
                    message: "Created index {{ outputs.create.indexUid }}"
                """
        )
    }
)
public class Create extends AbstractQuickwitIndexConfiguration implements RunnableTask<Create.Output> {
    @Schema(
        title = "Configuration format version",
        description = """
            Version of the index configuration format, which must match the version of your Quickwit
            cluster, for example `0.8`.

            Named `configVersion` and not `version` because `version` is reserved by Kestra to pin a
            plugin version.
            """
    )
    @PluginProperty(group = "main")
    private Property<String> configVersion;

    @Override
    public Create.Output run(RunContext runContext) throws Exception {
        String rIndex = required(runContext, getIndex(), "index");
        String version = runContext.render(this.configVersion).as(String.class).orElse(null);
        HttpRequest request = request(runContext, "POST", "indexes", indexConfiguration(runContext, rIndex, version)).build();

        IndexMetadata metadata;
        try (var client = client(runContext)) {
            metadata = execute(client, request, IndexMetadata.class, "creation of index '" + rIndex + "'");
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
            description = "ID of the created index."
        )
        private String index;

        @Schema(
            title = "Index UID",
            description = "Server-generated unique identifier of the created index."
        )
        private String indexUid;

        @Schema(
            title = "Creation timestamp",
            description = "Creation timestamp of the index, in seconds."
        )
        private Long createTimestamp;

        @Schema(
            title = "Index metadata",
            description = "Full metadata of the created index, including its effective configuration and sources."
        )
        private IndexMetadata metadata;
    }
}