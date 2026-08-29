from typing import TypedDict, List, Dict, Any

from langgraph.graph import StateGraph, END
from google import genai
from google.genai import types

from config import settings
from services.tools.retrieval_tool import retrieve_context

client = genai.Client(api_key=settings.gemini_api_key)

RETRIEVE_TOOL = types.FunctionDeclaration(
    name="retrieve_context",
    description=(
        "Search this workspace's indexed documents for context relevant to the user's "
        "question. Call this whenever the question could be answered from workspace "
        "documents (specific content, files, facts, data). Do NOT call this for "
        "greetings, small talk, or general questions unrelated to any document "
        "(e.g. 'hello', 'what can you do', 'what is 2+2')."
    ),
    parameters=types.Schema(type="OBJECT", properties={}),
)

AGENT_TOOL = types.Tool(function_declarations=[RETRIEVE_TOOL])


class RagState(TypedDict):
    question: str
    workspace_id: str
    tool_calls_made: List[str]
    retrieved_chunks: List[Dict[str, Any]]
    answer: str
    sources: List[Dict[str, Any]]


def agent_node(state: RagState) -> RagState:
    state.setdefault("tool_calls_made", [])
    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=state["question"],
            config=types.GenerateContentConfig(
                tools=[AGENT_TOOL],
                tool_config=types.ToolConfig(
                    function_calling_config=types.FunctionCallingConfig(mode="AUTO")
                ),
            ),
        )
    except Exception as e:
        raise RuntimeError(f"Gemini agent decision failed: {e}") from e

    wants_retrieval = bool(resp.function_calls) and any(
        fc.name == "retrieve_context" for fc in resp.function_calls
    )
    if wants_retrieval:
        state["tool_calls_made"] = ["retrieve"]  # decision recorded; retrieve_node executes it
    return state


def route_after_agent(state: RagState) -> str:
    return "retrieve" if "retrieve" in state.get("tool_calls_made", []) else "generate"


def retrieve_node(state: RagState) -> RagState:
    state["retrieved_chunks"] = retrieve_context(state["question"], state["workspace_id"])
    return state


def generate_node(state: RagState) -> RagState:
    chunks = state.get("retrieved_chunks", [])
    retrieval_attempted = "retrieve" in state.get("tool_calls_made", [])

    if retrieval_attempted and not chunks:
        state["answer"] = "No relevant context was found in this workspace to answer the question."
        state["sources"] = []
        return state

    if chunks:
        context = "\n\n".join(f"[{i}] {c['text']}" for i, c in enumerate(chunks))
        prompt = (
            "Answer the question using only the context below. "
            "If the context doesn't contain the answer, say so.\n\n"
            f"Context:\n{context}\n\nQuestion: {state['question']}"
        )
    else:
        prompt = state["question"]

    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=prompt,
        )
        state["answer"] = resp.text
    except Exception as e:
        raise RuntimeError(f"Gemini generation failed: {e}") from e

    state["sources"] = chunks
    return state


graph_builder = StateGraph(RagState)
graph_builder.add_node("agent", agent_node)
graph_builder.add_node("retrieve", retrieve_node)
graph_builder.add_node("generate", generate_node)
graph_builder.set_entry_point("agent")
graph_builder.add_conditional_edges(
    "agent", route_after_agent, {"retrieve": "retrieve", "generate": "generate"}
)
graph_builder.add_edge("retrieve", "generate")
graph_builder.add_edge("generate", END)

rag_graph = graph_builder.compile()  # compiled once, reused across requests