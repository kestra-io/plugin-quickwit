package io.kestra.plugin.quickwit.index;

import io.kestra.core.models.tasks.Output;
import io.kestra.plugin.quickwit.models.IndexMetadata;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

@Getter
public class IndexConfigurationOutput implements Output {
    @Schema(
        title = "Index ID",
        description = """
            ID of the index.
            """
    )
    private final String index;

    @Schema(
        title = "Index UID",
        description = """
            Server-generated unique identifier of the index.
            """
    )
    private final String indexUid;

    @Schema(
        title = "Creation timestamp",
        description = """
            Creation timestamp of the index, in seconds.
            """
    )
    private final Long createTimestamp;

    @Schema(
        title = "Index metadata",
        description = """
            Full metadata of the index, including its effective configuration and sources.
            """
    )
    private final IndexMetadata metadata;

    IndexConfigurationOutput(String index, IndexMetadata metadata) {
        this.index = index;
        this.indexUid = metadata.getIndexUid();
        this.createTimestamp = metadata.getCreateTimestamp();
        this.metadata = metadata;
    }
}
