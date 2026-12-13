"""One checked org.json input for the JVM-only Android regression tests."""
import hashlib
from http.client import HTTPException
import os
from pathlib import Path
import tempfile
from urllib.request import urlopen


NAME = 'json-20240303.jar'
SHA256 = '3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed'
BASES = ('https://repo.maven.apache.org/maven2/', 'https://repo1.maven.org/maven2/',
         'https://maven-central.storage-download.googleapis.com/maven2/')


def json_jar(root):
    cache = root / 'build/ai-protocol-check'
    dest = cache / NAME
    override = os.environ.get('JSON_JAR')
    gradle = Path.home() / '.gradle/caches/modules-2/files-2.1/org.json/json/20240303'

    def verified(stream):
        data = stream.read(1024 * 1024)
        if hashlib.sha256(data).hexdigest() != SHA256:
            raise ValueError('Unexpected SHA-256 for ' + NAME)
        return data

    def publish(data):
        cache.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=cache, delete=False) as tmp:
            partial = Path(tmp.name)
            try:
                tmp.write(data)
                tmp.close()
                partial.replace(dest)
            finally:
                partial.unlink(missing_ok=True)
        return dest

    if override:
        with Path(override).open('rb') as stream:
            data = verified(stream)
        if Path(override).resolve() != dest.resolve():
            return publish(data)
        return dest

    for source in [dest, *sorted(gradle.glob('*/' + NAME))]:
        if not source.is_file():
            continue
        with source.open('rb') as stream:
            data = verified(stream)
        return dest if source == dest else publish(data)

    last_error = None
    for base in BASES:
        try:
            with urlopen(base + 'org/json/json/20240303/' + NAME, timeout=20) as stream:
                data = verified(stream)
        except (OSError, HTTPException) as error:
            last_error = error
            continue
        return publish(data)
    raise RuntimeError('No Maven Central endpoint supplied ' + NAME) from last_error
