import re
import math
from typing import List, Dict, Any, Tuple

QUERY_STOPWORDS = {
    "what", "is", "are", "was", "were", "the", "an", "of", "in", "on", "at", "to", "for", "by",
    "with", "from", "under", "about", "and", "or", "my", "me", "you", "your", "we", "our", "they",
    "their", "his", "her", "this", "that", "these", "those", "how", "why", "where", "when", "who",
    "which", "can", "could", "should", "would", "will", "shall", "do", "does", "did", "has", "have",
    "had", "not", "no", "any", "some", "all", "be", "been", "being", "if", "then", "into", "over",
    "after", "before", "during", "also", "very", "just", "get", "tell", "please", "help", "give",
    "need", "want", "know", "explain", "act", "section", "provision", "provisions", "law", "laws",
    "rule", "rules", "fictional", "imaginary", "hypothetical", "fake", "en", "nu", "oru", "la",
    "enna", "epdi", "eppadi", "irukku", "kitta", "sollunga", "seivadhu", "செய்வது", "என்ன"
}

def tokenize_legal_text(text: str) -> List[str]:
    """
    Tokenizes legal text supporting English legal terms, Tamil characters, Act names, and Sections.
    """
    if not text:
        return []
    clean = text.lower()
    # Normalize punctuation while keeping alphanumeric and unicode script words
    tokens = re.findall(r"[\w\u0B80-\u0BFF\u0900-\u097F]+", clean)
    return [t for t in tokens if len(t) > 1]

def extract_substantive_tokens(text: str) -> List[str]:
    """
    Returns deduplicated substantive tokens with common question/boilerplate stopwords removed.
    """
    seen = set()
    result = []
    for tok in tokenize_legal_text(text):
        if tok in QUERY_STOPWORDS or tok in seen:
            continue
        seen.add(tok)
        result.append(tok)
    return result

class BM25OkapiIndexer:
    """
    BM25Okapi indexer for fast, keyword-exact legal retrieval over verified chunks.
    """

    def __init__(self, k1: float = 1.5, b: float = 0.75):
        self.k1 = k1
        self.b = b
        self.corpus: List[Dict[str, Any]] = []
        self.doc_lengths: List[int] = []
        self.avg_doc_len: float = 0.0
        self.df: Dict[str, int] = {}
        self.idf: Dict[str, float] = {}
        self.doc_tokens: List[List[str]] = []
        self.doc_token_sets: List[set] = []
        self.is_indexed: bool = False

    def build_index(self, chunks: List[Dict[str, Any]]):
        """
        Builds in-memory BM25 index over provided chunks.
        """
        self.corpus = chunks
        self.doc_lengths = []
        self.doc_tokens = []
        self.doc_token_sets = []
        self.df = {}
        n_docs = len(chunks)

        for chunk in chunks:
            sec_val = chunk.get('section')
            sec_part = f"Section {sec_val}" if sec_val not in (None, "", "None") else ""
            text = f"{chunk.get('title', '')} {chunk.get('act_name', '')} {sec_part} {chunk.get('text', '')}"
            tokens = tokenize_legal_text(text)
            self.doc_tokens.append(tokens)
            self.doc_lengths.append(len(tokens))

            # Calculate document frequencies
            seen = set(tokens)
            self.doc_token_sets.append(seen)
            for t in seen:
                self.df[t] = self.df.get(t, 0) + 1

        self.avg_doc_len = sum(self.doc_lengths) / max(1, n_docs)

        # Compute IDF for all terms
        self.idf = {}
        for term, freq in self.df.items():
            # Standard Lucene/BM25 IDF formula
            self.idf[term] = math.log(1 + (n_docs - freq + 0.5) / (freq + 0.5))

        self.is_indexed = True

    def search(self, query: str, top_k: int = 15) -> List[Tuple[int, float]]:
        """
        Calculates BM25 scores for query and returns list of (chunk_index, bm25_score).
        """
        if not self.is_indexed or not query.strip():
            return []

        q_tokens = extract_substantive_tokens(query)
        if not q_tokens:
            q_tokens = tokenize_legal_text(query)
        if not q_tokens:
            return []

        scores = [0.0] * len(self.corpus)

        for q_term in q_tokens:
            if q_term not in self.idf:
                continue
            idf_val = self.idf[q_term]

            for idx, d_tokens in enumerate(self.doc_tokens):
                tf = d_tokens.count(q_term)
                if tf == 0:
                    continue
                d_len = self.doc_lengths[idx]
                numerator = tf * (self.k1 + 1)
                denominator = tf + self.k1 * (1 - self.b + self.b * (d_len / self.avg_doc_len))
                scores[idx] += idf_val * (numerator / denominator)

        # Sort indices by descending BM25 score
        indexed_scores = [(i, round(score, 4)) for i, score in enumerate(scores) if score > 0.0]
        indexed_scores.sort(key=lambda x: x[1], reverse=True)
        return indexed_scores[:top_k]

    def get_term_coverage(self, query_tokens: List[str], doc_idx: int) -> Tuple[int, float]:
        """
        Returns (matched_count, coverage_ratio) of query_tokens against doc_idx.
        """
        if not query_tokens or doc_idx < 0 or doc_idx >= len(self.doc_token_sets):
            return 0, 0.0
        d_set = self.doc_token_sets[doc_idx]
        matched = sum(1 for tok in query_tokens if tok in d_set)
        return matched, matched / len(query_tokens)

bm25_indexer = BM25OkapiIndexer()
