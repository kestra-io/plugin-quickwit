package io.kestra.plugin.quickwit.index;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.annotations.PluginProperty;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.quickwit.models.IndexMetadata;

import io.swagger.v3.oas.annotations.media.Schema;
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
public class Create extends AbstractQuickwitIndexConfiguration implements RunnableTask<IndexConfigurationOutput> {
    @Schema(
        title = "Configuration format version",
        description = """
            Quickwit index configuration format version, for example `0.8`.
            Sent as `version` in the request.
            """
    )
    @PluginProperty(group = "main")
    private Property<String> configVersion;

    @Override
    public IndexConfigurationOutput run(RunContext runContext) throws Exception {
        var rIndex = required(runContext, getIndex(), "index");
        var rVersion = runContext.render(this.configVersion).as(String.class).orElse(null);
        var request = request(runContext, "POST", "indexes", indexConfiguration(runContext, rIndex, rVersion)).build();

        try (var client = client(runContext)) {
            var metadata = execute(client, request, IndexMetadata.class, "creation of index '" + rIndex + "'");
            return new IndexConfigurationOutput(rIndex, metadata);
        }
    }
}
